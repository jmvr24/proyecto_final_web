package com.proyectoUltimo.Proyecto.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Checkout form model for the academic sandbox flow.
 * Captures shipping details and an allowlisted simulated payment method only;
 * raw payment card data (PAN, expiry date, CVV) is never accepted.
 */
public class PaymentForm {

    @NotBlank(message = "El método de pago es obligatorio")
    @Pattern(
            regexp = "^(SIMULADO_TARJETA|SIMULADO_PSE|CONTRA_ENTREGA)$",
            message = "El método de pago seleccionado no es válido"
    )
    private String paymentMethod = "SIMULADO_TARJETA";

    @NotBlank(message = "La dirección de envío es obligatoria")
    @Size(max = 200, message = "La dirección no puede superar los 200 caracteres")
    private String address;

    @NotBlank(message = "La ciudad es obligatoria")
    @Size(max = 100, message = "La ciudad no puede superar los 100 caracteres")
    private String city;

    @NotBlank(message = "El estado o departamento es obligatorio")
    @Size(max = 100, message = "El estado o departamento no puede superar los 100 caracteres")
    private String state;

    @NotBlank(message = "El país es obligatorio")
    @Size(max = 100, message = "El país no puede superar los 100 caracteres")
    private String country;

    @NotBlank(message = "El código postal es obligatorio")
    @Size(min = 4, max = 10, message = "El código postal debe tener entre 4 y 10 caracteres")
    private String postalCode;

    private boolean saveInfo;

    private String carritoData;

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public boolean isSaveInfo() {
        return saveInfo;
    }

    public void setSaveInfo(boolean saveInfo) {
        this.saveInfo = saveInfo;
    }

    public String getCarritoData() {
        return carritoData;
    }

    public void setCarritoData(String carritoData) {
        this.carritoData = carritoData;
    }
}
