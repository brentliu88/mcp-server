package com.example.mcpserver.config;

import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Adds an additional plain HTTP connector while keeping HTTPS as the primary server port.
 */
@Configuration
public class DualProtocolServerConfig {

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> dualProtocolCustomizer(
            @Value("${server.http.enabled:true}") boolean httpEnabled,
            @Value("${server.http.port:8080}") int httpPort,
            @Value("${server.port:8443}") int httpsPort) {

        return factory -> {
            if (!httpEnabled || httpPort == httpsPort) {
                return;
            }

            Connector httpConnector = new Connector(TomcatServletWebServerFactory.DEFAULT_PROTOCOL);
            httpConnector.setScheme("http");
            httpConnector.setSecure(false);
            httpConnector.setPort(httpPort);
            factory.addAdditionalConnectors(httpConnector);
        };
    }
}
