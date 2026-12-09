package com.carpifinanzas.config;

import com.carpifinanzas.herramientas.HerramientasFinanzas;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Crea el ChatClient (el "cerebro") y le conecta las herramientas de finanzas. */
@Configuration
public class ConfiguracionIA {

    @Bean
    public ChatClient chatClient(ChatClient.Builder constructor, HerramientasFinanzas herramientas) {
        return constructor
                .defaultTools(herramientas)
                .build();
    }
}
