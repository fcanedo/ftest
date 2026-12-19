# Pre-built by sandcat (images/agent-base): devcontainers base, apt tools,
# Nix, devbox and the baseline shell tools.
FROM ghcr.io/virtuslab/sandcat-agent-base:1

# The devcontainers base image grants vscode passwordless sudo
# (/etc/sudoers.d/vscode: `vscode ALL=(root) NOPASSWD:ALL`). Sandcat's
# design gives the agent no legitimate sudo use — every root-phase step
# runs in the entrypoint (app-init.sh) before it drops to vscode via gosu.
# Remove the grant so the image is hardened even when run outside sandcat's
# compose; inside compose this is the image-level layer of the same defense
# whose runtime layer is `security_opt: no-new-privileges` (issue #12, #90).
USER root
RUN rm -f /etc/sudoers.d/vscode

# Devbox goes first: its layers are multi-GB, and anything above it that
# differs per agent or sandcat release would force a rebuild and re-export.

USER vscode

# Split into two layers so the common case (user drops a tool into
# devbox.tools.json) doesn't invalidate the expensive stack install.
#
# Layer A — stack packages only. Cached whenever devbox.stack.json is
# unchanged. Baseline entries resolve through the base image's
# devbox.lock, so only stack packages are downloaded. Keeping it out of
# the same COPY as devbox.tools.json lets a tools-only edit skip it.
COPY --chown=vscode:vscode devbox.stack.json /home/vscode/.local/share/devbox/global/default/devbox.json
RUN --mount=type=cache,target=/home/vscode/.cache/nix,uid=1000,gid=1000 \
    . /home/vscode/.nix-profile/etc/profile.d/nix.sh \
 && export NIX_CONFIG="eval-cache = false" \
 && devbox global install \
 && nix-collect-garbage

# Layer B — merge stack + user tools, install the delta, and bump the
# Nix priority of tools entries so they win file collisions against stack
# entries (e.g. tools' openjdk17 wins over stack's temurin-bin-25 for
# bin/java). /nix/store from Layer A carries over via the image filesystem,
# so devbox here only downloads what's new in the merged config.
#
# Tools override behavior:
#   * Same package name (jq): the merge drops stack's entry; tools' entry
#     is the only one devbox installs. No priority bump needed.
#   * Cross-family collision (openjdk17 vs temurin-bin-25): merge keeps
#     both; devbox installs both; then we snapshot which manifest entries
#     appeared in this layer (tools additions) and re-add each of their
#     store paths with --priority 3. Nix priority-based collision then
#     picks the priority-3 entry, and the sandcat Java block resolves
#     JAVA_HOME through bin/java to the tools JDK.
#
# Skipped when there are no tools and no committed devbox.lock: nothing
# would change, but devbox would still re-fetch the nixpkgs sources that
# Layer A's garbage collection removed (~1 min).
#
# devbox.loc[k] is the optional-file COPY idiom: picks up a committed
# devbox.lock without failing when absent.
COPY --chown=vscode:vscode devbox.stack.json devbox.tools.json /tmp/
COPY --chown=vscode:vscode devbox.loc[k] /tmp/devbox-user/
RUN --mount=type=cache,target=/home/vscode/.cache/nix,uid=1000,gid=1000 \
    if [ "$(jq '(.packages // []) | length' /tmp/devbox.tools.json)" = 0 ] \
       && [ ! -f /tmp/devbox-user/devbox.lock ]; then \
      echo "No devbox tools and no devbox.lock, skipping."; \
    else \
      NIX_PROFILE=$HOME/.local/share/devbox/global/default/.devbox/nix/profile/default \
   && { [ ! -f /tmp/devbox-user/devbox.lock ] \
        || cp /tmp/devbox-user/devbox.lock /home/vscode/.local/share/devbox/global/default/; } \
   && jq -r '[.. | .storePaths? // empty] | flatten | .[]' $NIX_PROFILE/manifest.json \
      | sort -u > /tmp/paths.before.txt \
   && jq -s 'def pkgname: split("@")[0]; (.[1].packages // []) as $tools | ($tools | map(pkgname)) as $tnames | {packages: (((.[0].packages // []) | map(select(pkgname as $n | $tnames | index($n) | not))) + $tools | unique)}' /tmp/devbox.stack.json /tmp/devbox.tools.json \
      > /home/vscode/.local/share/devbox/global/default/devbox.json \
   && . /home/vscode/.nix-profile/etc/profile.d/nix.sh \
   && export NIX_CONFIG="eval-cache = false" \
   && devbox global install \
   && jq -r '[.. | .storePaths? // empty] | flatten | .[]' $NIX_PROFILE/manifest.json \
      | sort -u > /tmp/paths.after.txt \
   && comm -23 /tmp/paths.after.txt /tmp/paths.before.txt > /tmp/tools-paths.txt \
   && while IFS= read -r storepath; do \
        [ -n "$storepath" ] || continue; \
        nix --extra-experimental-features "nix-command flakes" \
            profile add --priority 3 --profile $NIX_PROFILE "$storepath"; \
      done < /tmp/tools-paths.txt \
   && nix-collect-garbage; \
    fi \
 && rm -rf /tmp/devbox.stack.json /tmp/devbox.tools.json /tmp/devbox-user \
    /tmp/paths.before.txt /tmp/paths.after.txt /tmp/tools-paths.txt

# nix-collect-garbage in both layers drops what was only needed to install
# (nixpkgs sources, build inputs). Profile packages are GC roots and stay.
# eval-cache is off because the Nix eval cache in the ~/.cache/nix mount
# outlives the image layers and would point at .drv files collected here,
# failing the next build with "Cannot build '...-nix-shell-env.drv'".

# BuildKit --mount=type=cache above persists ~/.cache/nix (Nix's HTTP
# cache for .nar downloads) between builds on the same host. First cold
# build is unchanged (empty cache); subsequent stack changes reuse
# already-downloaded .nar files. Not portable to CI without a persistent
# cache action; harmless if absent (the RUN just downloads fresh).

USER root
# Hook packages into every shell via the sandcat profile.d sourcing
# machinery (app-init.sh sources /etc/profile.d/sandcat-*.sh into login
# shells and /etc/bash.bashrc). Source nix.sh first so `devbox` and
# the packages it manages resolve.
RUN printf '%s\n' \
    '. /home/vscode/.nix-profile/etc/profile.d/nix.sh 2>/dev/null || true' \
    'if command -v devbox >/dev/null 2>&1; then' \
    '    eval "$(devbox global shellenv 2>/dev/null)" || true' \
    'fi' > /etc/profile.d/sandcat-devbox.sh
USER vscode

# Install Claude Code (native binary — no Node.js required).
RUN curl -fsSL https://claude.ai/install.sh | bash

COPY --chmod=755 sandcat/scripts/app-init.sh /usr/local/bin/app-init.sh
COPY --chmod=755 sandcat/scripts/app-user-init.sh /usr/local/bin/app-user-init.sh
COPY --chmod=644 sandcat/scripts/java-env.sh /etc/profile.d/sandcat-java.sh
COPY --chown=vscode:vscode sandcat/tmux.conf /home/vscode/.tmux.conf

# Pre-create ~/.claude so Docker bind-mounts (CLAUDE.md, agents/, commands/)
# don't cause it to be created as root-owned.
RUN mkdir -p /home/vscode/.claude
RUN echo 'alias claude-yolo="claude --dangerously-skip-permissions"' >> /home/vscode/.bashrc

# Neovim plugins
RUN mkdir -p /home/vscode/.local/share/nvim /home/vscode/.local/state/nvim

USER root
# Snapshot the image-side /home/vscode state that the agent-home volume
# will mask at runtime (Nix and devbox profiles with symlinks into
# /nix/store, the sandcat helper dir with java-home + baseline cacerts,
# and .bashrc). app-init.sh rsyncs this back into the volume when the
# snapshot hash changes, so rebuilds that add/remove packages, switch JDKs
# or pull a new base image take effect without `docker compose down -v`
# (which would wipe auth Claude Code and force the IDE backend to re-upload).
#
# The hash covers the /nix/store paths both profiles resolve to, plus
# .bashrc. These change whenever the volume's symlinks would point at
# store paths missing from the image, e.g. after a base image update
# that leaves devbox.json unchanged. Unchanged rebuilds leave the hash
# stable so app-init.sh skips the sync entirely.
RUN mkdir -p /opt/sandcat/snapshots \
 && cp -a /home/vscode/.local/share/devbox /opt/sandcat/snapshots/devbox \
 && cp -a /home/vscode/.local/state/nix /opt/sandcat/snapshots/nix-state \
 && if [ -d /home/vscode/.local/share/sandcat ]; then \
      cp -a /home/vscode/.local/share/sandcat /opt/sandcat/snapshots/sandcat; \
    fi \
 && cp /home/vscode/.bashrc /opt/sandcat/snapshots/bashrc \
 && store_paths=$(readlink -e /home/vscode/.nix-profile \
      /home/vscode/.local/share/devbox/global/default/.devbox/nix/profile/default) \
 && { echo "$store_paths"; sha256sum /opt/sandcat/snapshots/bashrc; } \
    | sha256sum | cut -d' ' -f1 > /opt/sandcat/snapshots/hash

ENTRYPOINT ["/usr/local/bin/app-init.sh"]
