document.addEventListener('DOMContentLoaded', function () {
    const ALLOWED_PAYMENT_METHODS = new Set([
        'SIMULADO_TARJETA',
        'SIMULADO_PSE',
        'CONTRA_ENTREGA'
    ]);
    const FALLBACK_IMAGE = '/images/logo_avenida-rivera.ico';
    const SHIPPING_FEE = 5000;

    function formatCop(value) {
        if (window.AvenidaUI && typeof window.AvenidaUI.formatCop === 'function') {
            return window.AvenidaUI.formatCop(value);
        }
        const numeric = Number(value);
        if (!Number.isFinite(numeric)) {
            return '$0';
        }
        const rounded = Math.round(numeric);
        const sign = rounded < 0 ? '-' : '';
        return sign + '$' + Math.abs(rounded).toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    }

    const listaProductos = document.getElementById('lista-productos');
    const subtotalPagar = document.getElementById('subtotal-pagar');
    const envioPagar = document.getElementById('envio-pagar');
    const totalPagar = document.getElementById('total-pagar');
    const formularioPago = document.getElementById('formulario-pago');
    const formErrorAlert = document.getElementById('form-error-alert');
    const submitButton = document.getElementById('btn-confirmar-pago');

    const paymentMethod = document.getElementById('paymentMethod');
    const address = document.getElementById('address');
    const city = document.getElementById('city');
    const state = document.getElementById('state');
    const country = document.getElementById('country');
    const postalCode = document.getElementById('postalCode');

    if (!formularioPago || !listaProductos) {
        return;
    }

    // Enable progressive custom validation once JS is active.
    formularioPago.noValidate = true;

    function leerCarrito() {
        try {
            const raw = sessionStorage.getItem('carrito');
            if (!raw) {
                return [];
            }
            const parsed = JSON.parse(raw);
            return Array.isArray(parsed) ? parsed : [];
        } catch (_error) {
            return [];
        }
    }

    function obtenerImagenSegura(url) {
        if (typeof url !== 'string') {
            return FALLBACK_IMAGE;
        }
        const trimmed = url.trim();
        if (
            (trimmed.startsWith('/images/') || trimmed.startsWith('/uploads/')) &&
            !trimmed.includes('..') &&
            !trimmed.includes('//')
        ) {
            return trimmed;
        }
        return FALLBACK_IMAGE;
    }

    function mostrarErrorGeneral(mensaje) {
        if (!formErrorAlert) {
            return;
        }
        formErrorAlert.textContent = mensaje;
        formErrorAlert.classList.remove('d-none');
    }

    function limpiarErrorGeneral() {
        if (!formErrorAlert) {
            return;
        }
        formErrorAlert.textContent = '';
        formErrorAlert.classList.add('d-none');
    }

    function mostrarError(campo, mensaje) {
        if (!campo || !campo.parentElement) {
            return;
        }
        const errorPrevio = campo.parentElement.querySelector('.error-mensaje');
        if (errorPrevio) {
            errorPrevio.remove();
        }

        campo.classList.add('is-invalid');
        campo.setAttribute('aria-invalid', 'true');

        const errorDiv = document.createElement('div');
        errorDiv.className = 'error-mensaje text-danger small mt-1';
        errorDiv.textContent = mensaje;
        campo.parentElement.appendChild(errorDiv);
    }

    function limpiarError(campo) {
        if (!campo || !campo.parentElement) {
            return;
        }
        campo.classList.remove('is-invalid');
        campo.removeAttribute('aria-invalid');
        const errorMensaje = campo.parentElement.querySelector('.error-mensaje');
        if (errorMensaje) {
            errorMensaje.remove();
        }
    }

    function validarTextoObligatorio(valor, maxLen) {
        if (typeof valor !== 'string') {
            return false;
        }
        const trimmed = valor.trim();
        return trimmed.length > 0 && trimmed.length <= maxLen;
    }

    function validarCodigoPostal(codigo) {
        return typeof codigo === 'string' && /^\d{4,10}$/.test(codigo.trim());
    }

    function validarMetodoPago(metodo) {
        return typeof metodo === 'string' && ALLOWED_PAYMENT_METHODS.has(metodo);
    }

    function mostrarResumenCarrito(carrito) {
        let subtotal = 0;
        let itemsValidos = 0;
        listaProductos.replaceChildren();

        if (carrito.length === 0) {
            const emptyMsg = document.createElement('p');
            emptyMsg.className = 'text-center text-body-secondary mb-0';
            emptyMsg.textContent = 'Tu carrito está vacío';
            listaProductos.appendChild(emptyMsg);
        } else {
            const fragment = document.createDocumentFragment();

            carrito.forEach(function (item) {
                const precio = Number(item && item.precio);
                const cantidad = Number(item && item.cantidad);
                const precioValido = Number.isFinite(precio) && precio >= 0 ? precio : 0;
                const cantidadValida = Number.isInteger(cantidad) && cantidad > 0 ? cantidad : 0;
                if (cantidadValida > 0) {
                    itemsValidos += cantidadValida;
                }
                const subtotalItem = precioValido * cantidadValida;
                subtotal += subtotalItem;

                const nombre = item && typeof item.nombre === 'string' && item.nombre.trim() !== ''
                    ? item.nombre.trim()
                    : 'Producto';

                const listItem = document.createElement('div');
                listItem.className = 'list-group-item';

                const row = document.createElement('div');
                row.className = 'd-flex justify-content-between align-items-center gap-2';

                const leftGroup = document.createElement('div');
                leftGroup.className = 'd-flex align-items-center';

                const img = document.createElement('img');
                img.src = obtenerImagenSegura(item ? item.imagen : null);
                img.alt = nombre;
                img.className = 'product-image';

                const details = document.createElement('div');

                const title = document.createElement('p');
                title.className = 'fw-semibold mb-1';
                title.textContent = nombre;

                const qtyText = document.createElement('small');
                qtyText.className = 'text-body-secondary';
                qtyText.textContent = 'Cantidad: ' + cantidadValida;

                details.appendChild(title);
                details.appendChild(qtyText);

                leftGroup.appendChild(img);
                leftGroup.appendChild(details);

                const priceSpan = document.createElement('span');
                priceSpan.className = 'av-price flex-shrink-0';
                priceSpan.textContent = formatCop(subtotalItem);

                row.appendChild(leftGroup);
                row.appendChild(priceSpan);
                listItem.appendChild(row);
                fragment.appendChild(listItem);
            });

            listaProductos.appendChild(fragment);
        }

        const shipping = itemsValidos > 0 ? SHIPPING_FEE : 0;
        const total = subtotal + shipping;
        if (subtotalPagar) {
            subtotalPagar.textContent = formatCop(subtotal);
        }
        if (envioPagar) {
            envioPagar.textContent = formatCop(shipping);
        }
        if (totalPagar) {
            totalPagar.textContent = formatCop(total);
        }
    }

    // Reuse existing hidden carritoData field or create it if absent.
    let carritoDataInput = formularioPago.querySelector('input[name="carritoData"]');
    if (!carritoDataInput) {
        carritoDataInput = document.createElement('input');
        carritoDataInput.type = 'hidden';
        carritoDataInput.name = 'carritoData';
        formularioPago.appendChild(carritoDataInput);
    }

    function sincronizarCarritoInput(carrito) {
        carritoDataInput.value = JSON.stringify(carrito);
    }

    const carritoInicial = leerCarrito();
    mostrarResumenCarrito(carritoInicial);
    sincronizarCarritoInput(carritoInicial);

    // Clear errors on input; validate on blur to avoid premature warnings while typing.
    const requiredTextFields = [
        { field: address, maxLen: 200, message: 'La dirección de envío es obligatoria' },
        { field: city, maxLen: 100, message: 'La ciudad es obligatoria' },
        { field: state, maxLen: 100, message: 'El estado o departamento es obligatorio' },
        { field: country, maxLen: 100, message: 'El país es obligatorio' }
    ];

    requiredTextFields.forEach(function (entry) {
        if (!entry.field) {
            return;
        }
        entry.field.addEventListener('input', function () {
            if (validarTextoObligatorio(entry.field.value, entry.maxLen)) {
                limpiarError(entry.field);
            }
        });
        entry.field.addEventListener('blur', function () {
            if (!validarTextoObligatorio(entry.field.value, entry.maxLen)) {
                mostrarError(entry.field, entry.message);
            } else {
                limpiarError(entry.field);
            }
        });
    });

    if (postalCode) {
        postalCode.addEventListener('input', function (event) {
            const digitsOnly = event.target.value.replace(/\D/g, '').substring(0, 10);
            event.target.value = digitsOnly;
            if (validarCodigoPostal(digitsOnly)) {
                limpiarError(postalCode);
            }
        });
        postalCode.addEventListener('blur', function () {
            if (!validarCodigoPostal(postalCode.value)) {
                mostrarError(postalCode, 'Código postal inválido (4 a 10 dígitos)');
            } else {
                limpiarError(postalCode);
            }
        });
    }

    if (paymentMethod) {
        paymentMethod.addEventListener('change', function () {
            if (validarMetodoPago(paymentMethod.value)) {
                limpiarError(paymentMethod);
            } else {
                mostrarError(paymentMethod, 'Selecciona un método de pago válido');
            }
        });
    }

    formularioPago.addEventListener('submit', function (event) {
        limpiarErrorGeneral();

        const carritoActual = leerCarrito();
        sincronizarCarritoInput(carritoActual);

        if (carritoActual.length === 0) {
            event.preventDefault();
            mostrarErrorGeneral('No hay productos en el carrito.');
            return;
        }

        let primerCampoInvalido = null;

        if (paymentMethod && !validarMetodoPago(paymentMethod.value)) {
            mostrarError(paymentMethod, 'Selecciona un método de pago válido');
            primerCampoInvalido = primerCampoInvalido || paymentMethod;
        } else if (paymentMethod) {
            limpiarError(paymentMethod);
        }

        requiredTextFields.forEach(function (entry) {
            if (!entry.field) {
                return;
            }
            if (!validarTextoObligatorio(entry.field.value, entry.maxLen)) {
                mostrarError(entry.field, entry.message);
                primerCampoInvalido = primerCampoInvalido || entry.field;
            } else {
                limpiarError(entry.field);
            }
        });

        if (postalCode && !validarCodigoPostal(postalCode.value)) {
            mostrarError(postalCode, 'Código postal inválido (4 a 10 dígitos)');
            primerCampoInvalido = primerCampoInvalido || postalCode;
        } else if (postalCode) {
            limpiarError(postalCode);
        }

        if (primerCampoInvalido) {
            event.preventDefault();
            mostrarErrorGeneral('Por favor corrige los errores en el formulario antes de continuar.');
            primerCampoInvalido.focus();
            return;
        }

        if (submitButton) {
            submitButton.disabled = true;
        }
    });
});
