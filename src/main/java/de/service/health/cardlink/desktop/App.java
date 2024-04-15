package de.service.health.cardlink.desktop;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.glassfish.tyrus.client.ClientManager;

import jakarta.websocket.DeploymentException;

public class App {
	
	private static Logger log = Logger.getLogger(App.class.getName());
    

	
	public void start(String[] args) {
		try {

		        
			// WebSocket-Verbindung herstellen
			ClientManager client = ClientManager.createClient();
			CardlinkWebSocketClientEndpoint cardlinkWebSocketClientEndpoint = null;
			if(args.length == 2) {
				cardlinkWebSocketClientEndpoint = new CardlinkWebSocketClientEndpoint(Integer.parseInt(args[0]), args[1]);
			} else if(args.length == 1) {
				cardlinkWebSocketClientEndpoint = new CardlinkWebSocketClientEndpoint(Integer.parseInt(args[0]));
			} else {
				cardlinkWebSocketClientEndpoint = new CardlinkWebSocketClientEndpoint();
			}
			client.connectToServer(cardlinkWebSocketClientEndpoint, new URI("wss://cardlink.service-health.de:8444/websocket/80276883662000004801-20220128"));
			
			try {
				cardlinkWebSocketClientEndpoint.closed.await(120, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
			
			
		} catch (URISyntaxException | DeploymentException | IOException e) {
			log.log(Level.SEVERE, "Can't connect to card", e);
			e.printStackTrace();
		}
	}
	
    public static void main(String[] args) {
		App app = new App();
		app.start(args);
		
	}
}