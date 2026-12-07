#!/bin/sh
# Runs one session per websocket url.
# Usage: PHONE_NUMBER=<phone-number> ./test-all.sh <websocket-url>...
# Without arguments the urls are read from test-urls.local (one per line, not under version control).
# Never commit production urls / SMC-B ids to this repository.
: "${PHONE_NUMBER:?Please set PHONE_NUMBER}"
if [ $# -eq 0 ]; then
	if [ ! -f test-urls.local ]; then
		echo "Usage: PHONE_NUMBER=<phone-number> $0 <websocket-url>... (or list urls in test-urls.local)" >&2
		exit 1
	fi
	set -- $(grep -v '^#' test-urls.local)
fi
mvn package -DskipTests
JAR=target/desktop-client-1.0.0.jar
for URL in "$@"; do
	java -jar $JAR --once "$PHONE_NUMBER" "$URL"
done
