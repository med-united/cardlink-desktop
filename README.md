# cardlink-desktop

```
ssh manuel@lhtufukeqw3tayq1.myfritz.net
cd git/cardlink-desktop
mvn install
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App"
```

If you want to use another card terminal instead of the second one (default). Use the following command:

```
# This will use the first card terminal
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="0"
```


```
# This will use the first card terminal with the phone number 01736322621
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621"
```

```
# This will use the first card terminal with the phone number 01736322621 and the Secunet Konnektor
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621 Secunet"
```

```
# This will use the first card terminal with the phone number 01736322621 and the Secunet Konnektor
mvn exec:java -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621 wss://cardlink.service-health.de:8444/websocket/80276003660000101448-20191217"
```

```
# This will use the first card terminal with the phone number 01736322621 and the Secunet Konnektor
mvn exec:java  -Dexec.mainClass="de.service.health.cardlink.desktop.App" -Dexec.args="01736322621 wss://cardlink-production.service-health.de:8444/websocket/80276003660000101448-20191217"
```

Demo Output in src/test/resources/log

 * Bernd-Blau.log (failed)
 * Elisabeth-Angermaenn.log (worked)
 * Johann-Uerban.log (worked)

