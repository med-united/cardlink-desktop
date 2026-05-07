package de.service.health.cardlink.desktop;

import jakarta.websocket.DeploymentException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Objects;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.glassfish.tyrus.client.ClientManager;
import org.glassfish.tyrus.client.ClientProperties;
import org.glassfish.tyrus.client.SslContextConfigurator;
import org.glassfish.tyrus.client.SslEngineConfigurator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.bridge.SLF4JBridgeHandler;

public class App {

	private static final Logger log = LoggerFactory.getLogger(App.class);

	public void start(String[] args) {
		try {
			// WebSocket-Verbindung herstellen
			ClientManager client = ClientManager.createClient();
			configureSSL(client);
			CardlinkWebSocketClientEndpoint cardlinkWebSocketClientEndpoint;

			if (args.length > 0) {
				cardlinkWebSocketClientEndpoint = new CardlinkWebSocketClientEndpoint(args[0]);
			} else {
				cardlinkWebSocketClientEndpoint = new CardlinkWebSocketClientEndpoint();
			}

			String konnektor = "Secunet";
			if (args.length == 2) {
				konnektor = args[1];
			}

			// Secunet
			var customUri = System.getProperty("cardlink.custom-uri");
			if (!Objects.isNull(customUri)) {
				client.connectToServer(
						cardlinkWebSocketClientEndpoint,
						new URI(customUri));
			} else {
				if ("Secunet".equals(konnektor)) {
					client.connectToServer(
							cardlinkWebSocketClientEndpoint,
							new URI("wss://cardlink.service-health.de:8444/websocket/80276883662000004801-20220128"));
				} else if ("KocoBox".equals(konnektor)) {
					// KocoBox
					client.connectToServer(
							cardlinkWebSocketClientEndpoint,
							new URI("wss://cardlink.service-health.de:8444/websocket/80276883580000040142-20201102"));
				} else if ("RISE".equals(konnektor)) {
					// RISE
					client.connectToServer(
							cardlinkWebSocketClientEndpoint,
							new URI("wss://cardlink.service-health.de:8444/websocket/80276003650110006580-20230112"));
				} else {
					// direct url
					System.out.println("URL: " + new URI(konnektor));
					client.connectToServer(cardlinkWebSocketClientEndpoint, new URI(konnektor));
				}
			}

			try {
				cardlinkWebSocketClientEndpoint.closed.await(120, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				log.error("Got interrupted", e);
			}


		} catch (URISyntaxException | DeploymentException | IOException e) {
			log.error("Can't connect to card", e);
		}
	}

	private static void configureSSL(ClientManager client) {
		String propertyFileLocation = System.getProperty("ssl.propertyFile", "ssl.properties");
		try {
			// Trust-all shortcut
			if ("true".equalsIgnoreCase(System.getProperty("ssl.trustAll"))) {
				SSLContext sslContext = SSLContext.getInstance("TLS");
				sslContext.init(
						null, new TrustManager[]{new X509TrustManager() {
							public X509Certificate[] getAcceptedIssuers() {
								return new X509Certificate[0];
							}

							public void checkClientTrusted(X509Certificate[] c, String a) {
							}

							public void checkServerTrusted(X509Certificate[] c, String a) {
							}
						}}, new SecureRandom());
				SslEngineConfigurator sslEngineConfigurator = new SslEngineConfigurator(sslContext);
				sslEngineConfigurator.setClientMode(true);
				sslEngineConfigurator.setHostnameVerifier((host, session) -> true);
				client.getProperties().put(ClientProperties.SSL_ENGINE_CONFIGURATOR, sslEngineConfigurator);
				return;
			}
			File file = new File(propertyFileLocation);
			if (file.exists()) {
				Properties properties = new Properties();

				try {
					FileInputStream fis = new FileInputStream(file);
					properties.load(fis);
					SslContextConfigurator sslContextConfigurator = new SslContextConfigurator();

					if (properties.containsKey("ssl.trustStoreFile")) {
						sslContextConfigurator.setTrustStoreFile(properties.getProperty("ssl.trustStoreFile"));
					}
					if (properties.containsKey("ssl.trustStorePassword")) {
						sslContextConfigurator.setTrustStorePassword(properties.getProperty("ssl.trustStorePassword"));
					}
					if (properties.containsKey("ssl.trustStoreType")) {
						sslContextConfigurator.setTrustStoreType(properties.getProperty("ssl.trustStoreType"));
					}
					if (properties.containsKey("ssl.keyStoreFile")) {
						sslContextConfigurator.setKeyStoreFile(properties.getProperty("ssl.keyStoreFile"));
					}
					if (properties.containsKey("ssl.keyStorePassword")) {
						sslContextConfigurator.setKeyStorePassword(properties.getProperty("ssl.keyStorePassword"));
					}
					if (properties.containsKey("ssl.keyStoreType")) {
						sslContextConfigurator.setKeyStoreType(properties.getProperty("ssl.keyStoreType"));
					}
					SslEngineConfigurator sslEngineConfigurator = new SslEngineConfigurator(
							sslContextConfigurator,
							true,
							false,
							false);

					client.getProperties().put(ClientProperties.SSL_ENGINE_CONFIGURATOR, sslEngineConfigurator);
					fis.close();
				} catch (IOException e) {
					log.error("SSL configuration failed", e);
				}
			}

		} catch (KeyManagementException | NoSuchAlgorithmException e) {
			throw new RuntimeException(e);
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
