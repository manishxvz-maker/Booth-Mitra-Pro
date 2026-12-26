#!/bin/sh
set -eu
cd "$(dirname "$0")/../.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
pkg=app/src/main/java/com/boothmitra/pro/warroom
java -m jdk.compiler/com.sun.tools.javac.Main -d "$tmp" "$pkg/BoothTurnoutStatus.java" "$pkg/TeamMember.java" "$pkg/BoothIssueAlert.java" docs/warroom-addon-test/TestAddon.java
java -ea -cp "$tmp" TestAddon
python docs/warroom-addon-test/test_local_journal.py
node web/test-warroom-helpers.js
