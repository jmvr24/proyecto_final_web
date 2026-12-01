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

    @GetMapping("/sobreNosotros")
    public String sobreNosotrs(){
        return "sobreNosotros";
    }

    @GetMapping("/ubicacion")
    public String ubicacion(){
        return "ubicacion";
    }

}
