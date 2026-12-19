ThisBuild / scalaVersion := "3.10.1"
ThisBuild / version      := "0.1.0-SNAPSHOT"

lazy val root = (project in file("."))
  .settings(
    name := "sandcat-test-sandbox",
    Compile / mainClass       := Some("main"),
    assembly / mainClass      := Some("main"),
    assembly / assemblyJarName := "game.jar",
    libraryDependencies += "org.scalameta" %% "munit" % "1.3.7" % Test
  )
