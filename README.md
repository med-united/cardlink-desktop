# cardlink-desktop

### build & run
```bash
mvn package -DskipTests
```
```bash
java -jar target/desktop-client-1.0.0.jar
```

#### run in PoPP mode (Proof of Patient Presence — skips SMS, sends registerEGK directly)
```bash
java -jar target/desktop-client-1.0.0.jar popp
```
```bash
java -jar target/desktop-client-1.0.0.jar popp Secunet
```
```bash
java -jar target/desktop-client-1.0.0.jar popp wss://<host>/websocket/<smc-b-id>
```

#### run in SMS mode with a phone number (replace with your own number to receive sms code)
```bash
java -jar target/desktop-client-1.0.0.jar <phone-number>
```

#### run with a phone number and a predefined RU-Konnektor (Secunet, KocoBox, or RISE)
```bash
java -jar target/desktop-client-1.0.0.jar <phone-number> Secunet
```

#### run with a phone number and a specific RU websocket url
```bash
java -jar target/desktop-client-1.0.0.jar <phone-number> wss://cardlink.service-health.de:8444/websocket/80276003660000101448-20191217
```

#### run with a phone number and a specific PU websocket url (use the id of your own SMC-B; never commit production ids)
```bash
java -jar target/desktop-client-1.0.0.jar <phone-number> wss://<production-host>:8444/websocket/<smc-b-id>
```

Console output shows a color-coded log level and message only — no date, no class name.
Requires an ANSI-capable terminal (standard on macOS/Linux).

#### Demo Output in src/test/resources/log

 * Bernd-Blau.log (failed)
 * Elisabeth-Angermaenn.log (worked)
 * Johann-Uerban.log (worked)

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
