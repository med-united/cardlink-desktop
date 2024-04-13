package de.service.health.cardlink.desktop;

import java.io.IOException;
import java.io.StringReader;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.logging.Logger;

import javax.smartcardio.Card;
import javax.smartcardio.CardChannel;
import javax.smartcardio.CardException;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.CommandAPDU;
import javax.smartcardio.ResponseAPDU;
import javax.smartcardio.TerminalFactory;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import jakarta.websocket.ClientEndpoint;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;

@ClientEndpoint
public class CardlinkWebSocketClientEndpoint {
	
	private static final Logger log = Logger.getLogger(CardlinkWebSocketClientEndpoint.class.getName());
	String cardSessionId = UUID.randomUUID().toString();
	
	Card card;
	CardChannel channel;
	private String correlationId;
	Session session;
	CountDownLatch closed = new CountDownLatch(1);
	
	

	public CardlinkWebSocketClientEndpoint() {
		this(1);
	}

    public CardlinkWebSocketClientEndpoint(int terminal) {
		try {
			connectToCard(terminal);
		} catch (CardException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	}
    
    private void connectToCard() throws CardException {
		connectToCard(1);
	}

	private void connectToCard(int terminalNo) throws CardException {
    	// show the list of available terminals
    	TerminalFactory factory = TerminalFactory.getDefault();
    	List<CardTerminal> terminals;
    	terminals = factory.terminals().list();
    	
    	// get the first terminal
    	CardTerminal terminal = terminals.get(terminalNo);
    	// establish a connection with the card
    	card = terminal.connect("T=1");
    	log.info("card: " + card);
    	channel = card.getBasicChannel();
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
        	String confirmSMSCode = "[\n"
        			+ "    {\n"
        			+ "        \"type\": \"confirmSMSCode\",\n"
        			+ "        \"smsCode\": 123456\n"
        			+ "    }\n"
        			+ "]";
        	log.info("Sending: "+confirmSMSCode);
			session.getBasicRemote().sendText(confirmSMSCode);
            String registerEgkMessage = generateRegisterEgkMessage();
            
            String registerEgk = "[{\n" +
                    "      \"type\": \"registerEGK\",\n" +
                    "      \"payload\": \"" + Base64.getEncoder().encodeToString(registerEgkMessage.getBytes()) + "\"\n" +
                    "    }, \""+cardSessionId+"\"]";
            
            log.info(registerEgk);
			session.getBasicRemote().sendText(registerEgk);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @OnMessage
    public void onMessage(String message) {
    	log.info("Received: "+message);
    	JsonValue value = Json.createReader(new StringReader(message)).readValue();
    	if(value instanceof JsonArray jsonArray) {
    		JsonObject firstMessage = jsonArray.get(0).asJsonObject();
    		if(jsonArray.size() == 3) {
                correlationId = jsonArray.getString(2);
            }
    		
    		String type = firstMessage.getString("type");

    		if("sendAPDU".equals(type)) {
    			String payload = firstMessage.getString("payload");
                String apduJson = new String(Base64.getDecoder().decode(payload));
                JsonObject apduJsonObject = Json.createReader(new StringReader(apduJson)).readObject();
                String apdu = apduJsonObject.getString("apdu");
                byte[] apduBytes = Base64.getDecoder().decode(apdu);
                byte[] response = sendCommand("Command "+apdu, apduBytes, true);
                
                String responseBase64 = Base64.getEncoder().encodeToString(response);
                String websocketMessage = "[{\"type\": \"sendAPDUResponse\", \"payload\": \"" + Base64.getEncoder().encodeToString(("{\"response\": \"" + responseBase64 + "\"}").getBytes()) + "\"}, \""+cardSessionId+"\", \""+correlationId+"\"]";
                log.info("Sending: "+websocketMessage);
                try {
					session.getBasicRemote().sendText(websocketMessage);
				} catch (IOException e) {
					e.printStackTrace();
				}
                
    		} else if("genericErrorMessage".equals(type)) {
				log.severe(new String(Base64.getDecoder().decode(firstMessage.getString("payload"))));
			}
    		
    	}
    }

    @OnError
    public void onError(Throwable t) {
        t.printStackTrace();
    }

    @OnClose
    public void onClose(Session session) {
    	log.info("Websocket closed");
        closed.countDown();
        try {
			card.disconnect(true);
		} catch (CardException e) {
			e.printStackTrace();
		}
    }

    private byte[] sendCommand(String action, byte[] command) {
    	return sendCommand(action, command, false);
    }
    private byte[] sendCommand(String action, byte[] command, boolean withResponseCode) {
	    log.info("To card "+HexFormat.of().formatHex(command));
	    try {
	        ResponseAPDU commandResponse = channel.transmit(new CommandAPDU(command));
	        log.info(action+" response "+HexFormat.of().formatHex(commandResponse.getBytes()));
	
	        if (commandResponse.getSW() != 0x9000) {
	            throw new IllegalStateException(action+" failed, status: "
	                    + HexFormat.of().formatHex(commandResponse.getBytes()));
	        }
	        return withResponseCode ? commandResponse.getBytes() : commandResponse.getData();
	    } catch (CardException e) {
	        throw new IllegalStateException(e);
	    }
	
	}
}