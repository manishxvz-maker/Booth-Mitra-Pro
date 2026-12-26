#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/../.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$TMP" docs/workspace-test/android/content/SharedPreferences.java \
app/src/main/java/com/boothmitra/pro/workspace/WorkspaceDesign.java \
app/src/main/java/com/boothmitra/pro/workspace/WorkspaceDesignStore.java docs/workspace-test/TestWorkspaceDesign.java
java -cp "$TMP" TestWorkspaceDesign
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$TMP" -d "$TMP" \
app/src/main/java/com/boothmitra/pro/workspace/MapPresentation.java \
app/src/main/java/com/boothmitra/pro/workspace/MapPresentationStore.java docs/workspace-test/TestMapPresentation.java
java -cp "$TMP" TestMapPresentation
