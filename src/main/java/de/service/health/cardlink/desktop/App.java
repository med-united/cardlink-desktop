package de.service.health.cardlink.desktop;

import javax.smartcardio.Card;
import javax.smartcardio.CardException;
import javax.smartcardio.CardTerminal;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.glassfish.tyrus.client.ClientManager;
import org.glassfish.tyrus.client.ClientProperties;
import org.glassfish.tyrus.client.SslContextConfigurator;
import org.glassfish.tyrus.client.SslEngineConfigurator;

import jakarta.websocket.DeploymentException;
import org.slf4j.bridge.SLF4JBridgeHandler;

public class App {
	private static final Logger log = LoggerFactory.getLogger(App.class);

	public void start(String[] args) {
		ClientManager client = ClientManager.createClient();
		configureSSL(client);

		boolean once = java.util.Arrays.stream(args).anyMatch("--once"::equals);
		args = java.util.Arrays.stream(args).filter(a -> !"--once".equals(a)).toArray(String[]::new);

		boolean poppMode = args.length > 0 && args[0].equalsIgnoreCase("popp");
		String phoneNumber = (!poppMode && args.length > 0) ? args[0] : null;
		String konnektor = args.length > 1 ? args[1] : "Secunet";

		while (true) {
			CardTerminal terminal = waitForCardTerminal();
			Card card = null;
			try {
				card = terminal.connect("T=1");
				log.info("card: {}", card);
				CardlinkWebSocketClientEndpoint endpoint = poppMode
					? new CardlinkWebSocketClientEndpoint(true, card)
					: new CardlinkWebSocketClientEndpoint(phoneNumber, card);

				if ("Secunet".equals(konnektor)) {
					client.connectToServer(endpoint, new URI("wss://cardlink.service-health.de:8444/websocket/80276883662000004801-20220128"));
				} else if ("KocoBox".equals(konnektor)) {
					client.connectToServer(endpoint, new URI("wss://cardlink.service-health.de:8444/websocket/80276883580000040142-20201102"));
				} else if ("RISE".equals(konnektor)) {
					client.connectToServer(endpoint, new URI("wss://cardlink.service-health.de:8444/websocket/80276003650110006580-20230112"));
				} else {
					client.connectToServer(endpoint, new URI(konnektor));
				}
				try {
					boolean completed = endpoint.closed.await(120, TimeUnit.SECONDS);
					if (!completed) {
						log.warn("Session timed out after 120s, closing");
						try {
							endpoint.session.close();
						} catch (IOException e) {
							log.error("Error closing timed-out session: {}", e.getMessage());
						}
					}
				} catch (InterruptedException e) {
					log.error("Got interrupted: {}", e.getMessage());
				}
			} catch (CardException | URISyntaxException | DeploymentException | IOException e) {
				log.error("Can't connect: {}", e.getMessage());
				if (card != null) {
					try {
						card.disconnect(true);
					} catch (CardException ce) {
						log.error("Error disconnecting card: {}", ce.getMessage());
					}
				}
			}

			if (once) {
				return;
			}

			System.out.println();
			System.out.println("Please remove the card. The process will restart automatically once the card is removed.");
			System.out.println("Press Ctrl+C to quit.");
			System.out.println();
			waitForCardRemoval(terminal);
		}
	}

	private static CardTerminal waitForCardTerminal() {
		boolean messageShown = false;
		while (true) {
			try {
				return GematikCardUtil.findCardTerminalFor(GematikCardUtil.GematikCardType.EGK);
			} catch (CardException e) {
				if (!messageShown) {
					System.out.println();
					System.out.println("Please insert a card. The process will continue automatically once a card is detected.");
					System.out.println("Press Ctrl+C to quit.");
					System.out.println();
					messageShown = true;
				}
				try {
					Thread.sleep(2000);
				} catch (InterruptedException ie) {
					Thread.currentThread().interrupt();
					System.exit(0);
				}
			}
		}
	}

	private static void waitForCardRemoval(CardTerminal terminal) {
		while (true) {
			try {
				if (!terminal.isCardPresent()) {
					return;
				}
				terminal.waitForCardAbsent(2000);
			} catch (CardException e) {
				return;
			}
		}
	}

    private static void configureSSL(ClientManager client) {
		String propertyFileLocation = System.getProperty("ssl.propertyFile", "ssl.properties");
		File file = new File(propertyFileLocation);
		if(file.exists()) {
			Properties properties = new Properties();
			try {
				FileInputStream fis = new FileInputStream(file);
				properties.load(fis);
				SslContextConfigurator sslContextConfigurator = new SslContextConfigurator();

				if(properties.containsKey("ssl.trustStoreFile")) {
					sslContextConfigurator.setTrustStoreFile(properties.getProperty("ssl.trustStoreFile"));
				}
				if(properties.containsKey("ssl.trustStorePassword")) {
					sslContextConfigurator.setTrustStorePassword(properties.getProperty("ssl.trustStorePassword"));
				}
				if(properties.containsKey("ssl.trustStoreType")) {
					sslContextConfigurator.setTrustStoreType(properties.getProperty("ssl.trustStoreType"));
				}
				if(properties.containsKey("ssl.keyStoreFile")) {
					sslContextConfigurator.setKeyStoreFile(properties.getProperty("ssl.keyStoreFile"));
				}
				if(properties.containsKey("ssl.keyStorePassword")) {
					sslContextConfigurator.setKeyStorePassword(properties.getProperty("ssl.keyStorePassword"));
				}
				if(properties.containsKey("ssl.keyStoreType")) {
					sslContextConfigurator.setKeyStoreType(properties.getProperty("ssl.keyStoreType"));
				}
				SslEngineConfigurator sslEngineConfigurator = new SslEngineConfigurator(sslContextConfigurator, true, false, false);

				client.getProperties().put(ClientProperties.SSL_ENGINE_CONFIGURATOR, sslEngineConfigurator);
				fis.close();
			} catch (IOException e) {
				log.error("SSL configuration failed", e);
			}
		}
	}

	public static void main(String[] args) {
		long start = System.currentTimeMillis();
		initializeJULLoggingBridge();
		App app = new App();
		app.start(args);
		log.info("Run took {} ms", (System.currentTimeMillis() - start));
	}

	private static void initializeJULLoggingBridge() {
		// We have some libraries that make use of java.util.logging but our project uses SLF4J+logback
		// Hence, we make JUL redirect to our logging system. See: https://www.slf4j.org/api/org/slf4j/bridge/SLF4JBridgeHandler.html
		// 1. Remove all preexisting JUL handlers as only SLF4J+logback shall produce logs.
		SLF4JBridgeHandler.removeHandlersForRootLogger();
		// 2. Install the redirection JUL->SLF4J
		SLF4JBridgeHandler.install();
	}

}