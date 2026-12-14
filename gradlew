#!/bin/sh
# Minimal launcher: the real wrapper script only resolves the jar and execs the
# same main class, so keeping this short removes one more thing CI can break.
set -e

APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAVA_CMD="${JAVA_HOME:+$JAVA_HOME/bin/}java"

exec "$JAVA_CMD" \
    -Dorg.gradle.appname="$(basename -- "$0")" \
    -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
