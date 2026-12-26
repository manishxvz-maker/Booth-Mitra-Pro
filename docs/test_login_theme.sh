#!/bin/sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$TMP" "$ROOT/app/src/main/java/com/boothmitra/pro/workspace/LoginTheme.java" "$ROOT/docs/TestLoginTheme.java"
java -cp "$TMP" com.boothmitra.pro.workspace.TestLoginTheme
