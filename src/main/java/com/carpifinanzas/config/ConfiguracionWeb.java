package com.carpifinanzas.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configuración de las páginas web del proyecto.
 * Hace que la raíz del sitio ("/") y "/demo" muestren el dashboard de demostración.
 */
@Configuration
public class ConfiguracionWeb implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registro) {
        registro.addViewController("/").setViewName("forward:/demo.html");
        registro.addViewController("/demo").setViewName("forward:/demo.html");
        registro.addViewController("/panel").setViewName("forward:/panel.html");
        
    }
}