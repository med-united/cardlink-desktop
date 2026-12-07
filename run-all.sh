#!/bin/sh
# Runs the client against the RU test cards.
# Usage: PHONE_NUMBER=<phone-number> ./run-all.sh
: "${PHONE_NUMBER:?Please set PHONE_NUMBER}"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="$PHONE_NUMBER wss://cardlink.service-health.de:8444/websocket/80276883662000004801-20220128"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="$PHONE_NUMBER wss://cardlink.service-health.de:8444/websocket/3-SMC-B-Testkarte--883110000147807"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="$PHONE_NUMBER wss://cardlink.service-health.de:8444/websocket/3-SMC-B-Testkarte--883110000147805"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="$PHONE_NUMBER wss://cardlink.service-health.de:8444/websocket/80276883580000040142-20201102"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="$PHONE_NUMBER wss://cardlink.service-health.de:8444/websocket/3-SMC-B-Testkarte--883110000147804"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="$PHONE_NUMBER wss://cardlink.service-health.de:8444/websocket/80276003650110006580-20230112"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="$PHONE_NUMBER wss://cardlink.service-health.de:8444/websocket/3-SMC-B-Testkarte--883110000147793"
