package de.service.health.cardlink.desktop;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import jakarta.websocket.*;
import org.apache.commons.text.StringEscapeUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.smartcardio.*;
import javax.xml.XMLConstants;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

@ClientEndpoint
public class CardlinkWebSocketClientEndpoint {

    private static final Logger log = LoggerFactory.getLogger(CardlinkWebSocketClientEndpoint.class);
    String cardSessionId = UUID.randomUUID().toString();
    private final AtomicInteger count = new AtomicInteger(0);
    private final Card card;
    private final CardChannel channel;
    String smsCode;
    private String correlationId;
    Session session;
    private final String phoneNumber;
    private final boolean poppMode;
    final CountDownLatch closed = new CountDownLatch(1);

    public CardlinkWebSocketClientEndpoint(Card card) {
        this(null, card);
    }

    public CardlinkWebSocketClientEndpoint(String phoneNumber, Card card) {
        this.poppMode = false;
        this.phoneNumber = phoneNumber;
        this.card = card;
        this.channel = card.getBasicChannel();
    }

    public CardlinkWebSocketClientEndpoint(boolean poppMode, Card card) {
        this.poppMode = poppMode;
        this.phoneNumber = null;
        this.card = card;
        this.channel = card.getBasicChannel();
    }

    public String generateRegisterEgkMessage() {
        byte[] fcp = sendCommand("SELECT, AID, first occurrence, Antwortdaten mit FCP", HexFormat.of().parseHex("00a40404000000"));
        // short file identifier 0x1D
        byte[] atr = sendCommand("Read Binary EF.ATR", HexFormat.of().parseHex("00b09d00000000"));
        // short file identifier 0x02
        byte[] gdo = sendCommand("Read Binary EF.GDO", HexFormat.of().parseHex("00b08200000000"));
        // short file identifier 0x11
        byte[] cardVersion = sendCommand("Read EF.Version2", HexFormat.of().parseHex("00b09100000000"));


        sendCommand("SELECT FILE EF ESIGN", HexFormat.of().parseHex("00a4040c0aa000000167455349474e"));
        byte[] x509AuthRSA = sendCommand("Read Binary MF / DF.ESIGN / EF.C.CH.AUT.R2048", HexFormat.of().parseHex("00b08100000000"));
        byte[] x509AuthECC = sendCommand("Read Binary MF / DF.ESIGN / EF.C.CH.AUT.E256", HexFormat.of().parseHex("00b08400000000"));

        sendCommand("SELECT FILE MF", HexFormat.of().parseHex("00a4040c07d2760001448000"));
        byte[] cvcAuth = sendCommand("READ BINARY MF / EF.C.eGK.AUT_CVC.E256", HexFormat.of().parseHex("00b08600000000"));
        byte[] cvcCA = sendCommand("READ BINARY MF / EF.C.CA.CS.E256", HexFormat.of().parseHex("00b08700000000"));

        String json = Json.createObjectBuilder()
                .add("cardSessionId", cardSessionId)
                .add("gdo", Base64.getEncoder().encodeToString(gdo))
                .add("atr", Base64.getEncoder().encodeToString(atr))
                .add("cardVersion", Base64.getEncoder().encodeToString(cardVersion))
                .add("x509AuthRSA", Base64.getEncoder().encodeToString(x509AuthRSA))
                .add("x509AuthECC", Base64.getEncoder().encodeToString(x509AuthECC))
                .add("cvcAuth", Base64.getEncoder().encodeToString(cvcAuth))
                .add("cvcCA", Base64.getEncoder().encodeToString(cvcCA))
                .add("client", "COM").build().toString();
        return json;
    }

    @OnOpen
    public void onOpen(Session session) {
        this.session = session;
        try {
            if (poppMode) {
                sendRegisterEGK(session);
            } else {
                String textTemplate = "Bitte geben Sie in Cardlink-Desktop folgenden Code ein: {0}";
                String requestSMSCode = buildMessage("requestSMSCode", "{\"senderId\": \"ws-sms\",\r\n        \"textTemplate\": \"" + textTemplate + "\",\r\n        \"phoneNumber\": \"" + this.phoneNumber + "\",\r\n        \"textReassignmentTemplate\": \"Ihre Gesundheitskarte {0} wurde der Telefonnummer {1} neu zugeordnet. Wenn Sie diese Telefonnummer kennen, ist alles in Ordnung. Wenn Ihre Karte gestohlen wurde, lassen Sie diese bitte von Ihrer Versicherung sperren.\"\r\n    }");
                log.info("Sending: {}", requestSMSCode);
                session.getBasicRemote().sendText(requestSMSCode);

                System.out.println();
                System.out.println("Please enter SMS code from phone");
                smsCode = new String(System.in.readNBytes(6));
                if (smsCode.length() < 6) {
                    log.error("Could not read 6-digit SMS code (got {} chars), closing", smsCode.length());
                    session.close();
                    return;
                }
                // drain rest of line (the Enter keypress) to avoid bleed into subsequent stdin reads
                int b;
                while ((b = System.in.read()) != '\n' && b != -1 && b != '\r');
                System.out.println();

                onMessage(smsCode);
            }
        } catch (IOException | RuntimeException e) {
            log.error("onOpen failed: {}", e.getMessage());
            try {
                session.close();
            } catch (IOException ce) {
                log.error("Error closing session after onOpen failure: {}", ce.getMessage());
            }
        }
    }

    private void sendConfirmSMSCodeAndRegisterEGK(Session session, String smsCode) throws IOException {
        String confirmSMSCode = buildMessage("confirmSMSCode", "{\"smsCode\": \"" + smsCode + "\"}");
        log.info("Sending: {}", confirmSMSCode);
        session.getBasicRemote().sendText(confirmSMSCode);
        sendRegisterEGK(session);
    }

    private void sendRegisterEGK(Session session) throws IOException {
        String registerEgkMessage = generateRegisterEgkMessage();
        String registerEgk = buildMessage("registerEGK", registerEgkMessage);
        log.info("registerEGK: {}", registerEgk);
        session.getBasicRemote().sendText(registerEgk);
    }

    public String buildMessage(String type, String payload) {
        return "[{\"type\": \"" + type + "\", \"payload\": \"" + Base64.getEncoder().encodeToString(payload.getBytes()) + "\"}, \"" + cardSessionId + "\", \"" + UUID.randomUUID().toString() + "\"]";
    }

    @OnMessage
    public void onMessage(String message) {
        log.info("Received: {}", message);

        if (!poppMode && message.length() == 6) {
            try {
                sendConfirmSMSCodeAndRegisterEGK(session, message);
                return;
            } catch (IOException e) {
                log.error("confirmSMSandRegisterEGK failed: {}", e.getMessage());
            }
        }
        if (message.charAt(0) == '[' || message.charAt(0) == '{') {
            JsonValue value = Json.createReader(new StringReader(message)).readValue();
            if (value instanceof JsonArray jsonArray) {
                JsonObject firstMessage = jsonArray.get(0).asJsonObject();
                String result = decodePayload(firstMessage);
                log.info("DecodedPayload: " + result);

                if (jsonArray.size() == 3) {
                    correlationId = jsonArray.getString(2, "");
                }

                String type = firstMessage.getString("type");

                if ("sendAPDU".equals(type)) {
                    String payload = firstMessage.getString("payload");
                    String apduJson = new String(Base64.getDecoder().decode(payload));
                    JsonObject apduJsonObject = Json.createReader(new StringReader(apduJson)).readObject();
                    String apdu = apduJsonObject.getString("apdu");
                    byte[] apduBytes = Base64.getDecoder().decode(apdu);
                    byte[] response = sendCommand("Command " + apdu, apduBytes, true);

                    String responseBase64 = Base64.getEncoder().encodeToString(response);
                    String websocketMessage = "[{\"type\": \"sendAPDUResponse\", \"payload\": \"" + Base64.getEncoder().encodeToString(("{\"response\": \"" + responseBase64 + "\"}").getBytes()) + "\"}, \"" + cardSessionId + "\", \"" + correlationId + "\"]";
                    log.info("Sending: {}", websocketMessage);
                    try {
                        session.getBasicRemote().sendText(websocketMessage);
                    } catch (IOException e) {
                        log.error("Got an IOException when trying to send APDU response: {}", e.getMessage());
                    }
                } else if ("eRezeptBundlesFromAVS".equals(type)) {
                    try {
                        prettyPrintBundle(firstMessage);
                        session.close();
                    } catch (IOException e) {
                        log.error("Failed pretty printing eRezeptBundlesFromAVS: {}", e.getMessage());
                    }
                } else if ("receiveTasklistError".equals(type)) {
                    String payload = firstMessage.getString("payload");
                    JsonObject errorPayload = Json.createReader(new StringReader(new String(Base64.getDecoder().decode(payload)))).readObject();
                    String errormessage = errorPayload.getString("errormessage", errorPayload.toString());
                    log.error("receiveTasklistError: {}", errormessage.split("\n")[0]);
                    try {
                        session.close();
                    } catch (IOException e) {
                        log.error("Got an IOException when trying to close session: {}", e.getMessage());
                    }
                } else if ("genericErrorMessage".equals(type)) {
                    log.error("ERROR: {}", new String(Base64.getDecoder().decode(firstMessage.getString("payload"))));
                    try {
                        session.close();
                    } catch (IOException e) {
                        log.error("Got an IOException when trying to close session: {}", e.getMessage());
                    }
                }

            }
        } else {
            log.warn("Unknown message: {}", message);
        }
    }

    private static String decodePayload(JsonObject firstMessage) {
        String payloadLog = firstMessage.getString("payload", firstMessage.get("payload").toString());
        String payloadDecoded = payloadLog.equals("null") ? "null" : new String(Base64.getDecoder().decode(payloadLog), StandardCharsets.UTF_8);
        String result = firstMessage.toString().replaceFirst("(\"payload\":\\s*\")([^\"]+)(\")", "$1" + Matcher.quoteReplacement(payloadDecoded) + "$3");
        return result;
    }

    @OnError
    public void onError(Throwable t) {
        log.error("Websocket client onError called", t);
        closed.countDown();
    }

    @OnClose
    public void onClose(Session session) {
        log.info("Websocket closed");
        closed.countDown();
        try {
            card.disconnect(true);
        } catch (CardException e) {
            log.error("Error when trying to disconnect card: {}", e.getMessage());
        }
    }

    private byte[] sendCommand(String action, byte[] command) {
        return sendCommand(action, command, false);
    }

    private byte[] sendCommand(String action, byte[] command, boolean withResponseCode) {
        log.info("To card {}", HexFormat.of().formatHex(command));
        try {
            ResponseAPDU commandResponse = channel.transmit(new CommandAPDU(command));
            log.info("{} response {}", action, HexFormat.of().formatHex(commandResponse.getBytes()));

            //if (commandResponse.getSW() != 0x9000) {
            //    throw new IllegalStateException(action+" failed, status: "
            //            + HexFormat.of().formatHex(commandResponse.getBytes()));
            //}
            return withResponseCode ? commandResponse.getBytes() : commandResponse.getData();
        } catch (CardException e) {
            throw new IllegalStateException(e);
        }
    }

    private void prettyPrintBundle(JsonObject firstMessage) {
        try {
            var payload = firstMessage.getString("payload");
            var jsonPayload = new String(Base64.getDecoder().decode(payload));
            try (var sr = new StringReader(jsonPayload);
                 var jr = Json.createReader(sr)) {
                var bundles = jr.readObject().get("bundles").asJsonArray();
                for (var bundle : bundles) {
                    prettyXml(bundle);
                }
            }
        } catch (Exception e) {
            log.error("Error printing XML: {}", e.getMessage());
        }
    }

    public static void prettyXml(JsonValue bundle) {
        try {
            String jsonEscaped = bundle.toString();
            String xml = StringEscapeUtils.unescapeJson(jsonEscaped.substring(1, jsonEscaped.length() - 1));
            Source xmlInput = new StreamSource(new StringReader(xml));
            try (StringWriter stringWriter = new StringWriter()) {
                StreamResult xmlOutput = new StreamResult(stringWriter);
                TransformerFactory transformerFactory = TransformerFactory.newInstance();
                transformerFactory.setAttribute("indent-number", 2);
                transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
                transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
                Transformer transformer = transformerFactory.newTransformer();
                transformer.setOutputProperty(OutputKeys.INDENT, "yes");
                transformer.transform(xmlInput, xmlOutput);
                var prettyXml = xmlOutput.getWriter().toString();
                log.info("Pretty XML:\n{}", prettyXml);
            }
        } catch (Exception e) {
            log.error("Bundle is not not XML: {}", bundle);
        }
    }

}