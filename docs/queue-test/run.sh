#!/bin/sh
set -eu
cd "$(dirname "$0")/../.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$TMP" app/src/main/java/com/boothmitra/pro/db/QueueLayout.java docs/queue-test/TestQueueLayout.java
java -cp "$TMP" TestQueueLayout
python docs/queue-test/test_migration.py
