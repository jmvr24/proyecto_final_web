package com.proyectoUltimo.Proyecto.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller serving public informational views.
 */
@Controller
public class HomeController {

    /**
     * Renders the public landing page.
     */
    @GetMapping("/")
    public String home() {
        return "index";
    }

    /**
     * Renders the about-us page.
     */
    @GetMapping("/sobreNosotros")
    public String sobreNosotros() {
        return "sobreNosotros";
    }

    /**
     * Renders the location page.
     */
    @GetMapping("/ubicacion")
    public String ubicacion() {
        return "ubicacion";
    }
}
