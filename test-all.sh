#!/bin/sh
mvn package -DskipTests
JAR=target/desktop-client-1.0.0.jar
PHONE_NUMBER=01736322621
java -jar $JAR --once $PHONE_NUMBER wss://cardlink-production.service-health.de:8444/websocket/3-09.2.158700.16.024
java -jar $JAR --once $PHONE_NUMBER wss://cardlink-production.service-health.de:8444/websocket/3-13.2.0000000396.10.116
java -jar $JAR --once wss://cardlink-production.service-health.de/websocket/3-04.2.0000330000.339
java -jar $JAR --once $PHONE_NUMBER wss://cardlink-production.service-health.de:8445/websocket/3-01.2.1528004000.591
java -jar $JAR --once $PHONE_NUMBER wss://cardlink-production.service-health.de:8445/websocket/3-03.2.1010240000.10.625