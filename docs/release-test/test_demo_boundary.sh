#!/bin/sh
set -eu
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
# CI JDK 17 has javac; the cloud test JRE also exposes compiler module.
java -m jdk.compiler/com.sun.tools.javac.Main -d "$work" app/src/main/java/com/boothmitra/pro/DemoBoundary.java docs/release-test/TestDemoBoundary.java
java -cp "$work" TestDemoBoundary
