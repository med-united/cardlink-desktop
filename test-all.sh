#!/bin/sh
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621 wss://cardlink-production.service-health.de:8444/websocket/3-09.2.158700.16.024"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621 wss://cardlink-production.service-health.de:8444/websocket/3-13.2.0000000396.10.116"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="wss://cardlink-production.service-health.de/websocket/3-04.2.0000330000.339"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621 wss://cardlink-production.service-health.de:8445/websocket/3-01.2.1528004000.591"
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621 wss://cardlink-production.service-health.de:8445/websocket/3-03.2.1010240000.10.625"
