#!/bin/sh
# Runs Gradle with the Java in .tools if it is there, otherwise with your own Java 25.
# Examples: ./dev.sh build    ./dev.sh test    ./dev.sh runClient
cd "$(dirname "$0")" || exit 1
for home in "$PWD"/.tools/jdk/*/Contents/Home; do
	if [ -x "$home/bin/java" ]; then
		export JAVA_HOME="$home"
		export GRADLE_USER_HOME="$PWD/.tools/gradle"
	fi
done
exec ./gradlew "$@"
