package com.proyectoUltimo.Proyecto.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Client-submitted cart item reference. Only product ID and requested quantity
 * are accepted; prices, names, and images are always resolved server-side from
 * the persisted product catalog.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class CartItemRequest {

    private Integer id;
    private Integer cantidad;

    public CartItemRequest() {
    }

    public CartItemRequest(Integer id, Integer cantidad) {
        this.id = id;
        this.cantidad = cantidad;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getCantidad() {
        return cantidad;
    }

    public void setCantidad(Integer cantidad) {
        this.cantidad = cantidad;
    }
}
