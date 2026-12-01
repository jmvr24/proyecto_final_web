document.addEventListener('DOMContentLoaded', function () {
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

    function notifyUser(message, variant) {
        if (window.AvenidaUI && typeof window.AvenidaUI.notify === 'function') {
            window.AvenidaUI.notify(message, variant || 'danger');
        }
    }

    function loadCartFromSession() {
        try {
            const raw = sessionStorage.getItem('carrito');
            if (!raw) {
                return [];
            }
            const parsed = JSON.parse(raw);
            if (!Array.isArray(parsed)) {
                return [];
            }
            return parsed
                .filter(item => item && typeof item === 'object')
                .map(item => {
                    const disponibles = Math.max(0, parseInt(item.disponibles, 10) || 0);
                    const parsedQty = Math.max(1, parseInt(item.cantidad, 10) || 1);
                    return {
                        id: String(item.id ?? ''),
                        nombre: String(item.nombre ?? 'Producto'),
                        precio: Number(item.precio) || 0,
                        imagen: sanitizeImageUrl(item.imagen),
                        disponibles,
                        cantidad: disponibles > 0 ? Math.min(parsedQty, disponibles) : 0
                    };
                })
                .filter(item => item.id.length > 0 && item.disponibles > 0 && item.cantidad > 0);
        } catch (_err) {
            return [];
        }
    }

    function sanitizeImageUrl(rawUrl) {
        if (typeof rawUrl !== 'string') {
            return FALLBACK_IMAGE;
        }
        const trimmed = rawUrl.trim();
        if ((trimmed.startsWith('/images/') || trimmed.startsWith('/uploads/'))
                && !trimmed.includes('..')
                && !trimmed.includes('//')) {
            return trimmed;
        }
        return FALLBACK_IMAGE;
    }

    let carrito = loadCartFromSession();

    const contadorCarrito = document.getElementById('contador-carrito');
    const listaCarrito = document.getElementById('lista-carrito');
    const carritoVacio = document.getElementById('carrito-vacio');
    const subtotalCarrito = document.getElementById('subtotal-carrito');
    const envioCarrito = document.getElementById('envio-carrito');
    const totalCarrito = document.getElementById('total-carrito');
    const btnPagar = document.getElementById('btn-pagar');
    const botonesAgregar = document.querySelectorAll('.agregar-carrito');

    function guardarCarritoEnSesion() {
        sessionStorage.setItem('carrito', JSON.stringify(carrito));
    }

    function actualizarCarrito() {
        const totalItems = carrito.reduce((total, item) => total + item.cantidad, 0);
        if (contadorCarrito) {
            contadorCarrito.textContent = String(totalItems);
        }

        const isEmpty = carrito.length === 0;
        if (carritoVacio) {
            carritoVacio.classList.toggle('d-none', !isEmpty);
        }
        if (btnPagar) {
            btnPagar.disabled = isEmpty;
        }

        const subtotal = carrito.reduce((total, item) => total + (item.precio * item.cantidad), 0);
        const shipping = isEmpty ? 0 : SHIPPING_FEE;
        const total = subtotal + shipping;

        if (subtotalCarrito) {
            subtotalCarrito.textContent = formatCop(subtotal);
        }
        if (envioCarrito) {
            envioCarrito.textContent = formatCop(shipping);
        }
        if (totalCarrito) {
            totalCarrito.textContent = formatCop(total);
        }

        guardarCarritoEnSesion();
    }

    function buildCartItemCard(item) {
        const card = document.createElement('div');
        card.className = 'card mb-2';
        card.dataset.id = item.id;

        const cardBody = document.createElement('div');
        cardBody.className = 'card-body p-3';

        const topRow = document.createElement('div');
        topRow.className = 'd-flex justify-content-between align-items-start gap-2';

        const infoWrapper = document.createElement('div');
        infoWrapper.className = 'd-flex align-items-start';

        const img = document.createElement('img');
        img.src = sanitizeImageUrl(item.imagen);
        img.alt = item.nombre;
        img.className = 'cart-item-img me-3';

        const details = document.createElement('div');

        const title = document.createElement('p');
        title.className = 'fw-semibold mb-1';
        title.textContent = item.nombre;

        const unitPrice = document.createElement('p');
        unitPrice.className = 'av-price small mb-1';
        unitPrice.textContent = formatCop(item.precio) + ' c/u';

        const stockInfo = document.createElement('small');
        stockInfo.className = 'text-body-secondary';
        stockInfo.textContent = 'Disponibles: ' + item.disponibles;

        details.append(title, unitPrice, stockInfo);
        infoWrapper.append(img, details);

        const controls = document.createElement('div');
        controls.className = 'd-flex align-items-center flex-shrink-0';

        const decreaseBtn = document.createElement('button');
        decreaseBtn.type = 'button';
        decreaseBtn.className = 'btn btn-sm btn-outline-dark quantity-control disminuir';
        decreaseBtn.dataset.id = item.id;
        decreaseBtn.setAttribute('aria-label', 'Disminuir cantidad de ' + item.nombre);
        decreaseBtn.textContent = '-';
        decreaseBtn.addEventListener('click', function () {
            const found = carrito.find(entry => entry.id === item.id);
            if (!found) {
                return;
            }
            if (found.cantidad > 1) {
                found.cantidad--;
            } else {
                carrito = carrito.filter(entry => entry.id !== item.id);
            }
            renderizarCarrito();
            actualizarCarrito();
        });

        const qtyInput = document.createElement('input');
        qtyInput.type = 'number';
        qtyInput.className = 'form-control form-control-sm quantity-input mx-1';
        qtyInput.value = String(item.cantidad);
        qtyInput.min = '1';
        qtyInput.max = String(item.disponibles);
        qtyInput.dataset.id = item.id;
        qtyInput.setAttribute('aria-label', 'Cantidad de ' + item.nombre);
        qtyInput.addEventListener('change', function () {
            const cantidad = parseInt(this.value, 10);
            const found = carrito.find(entry => entry.id === item.id);
            if (!found) {
                return;
            }
            const maxDisponible = Math.max(1, found.disponibles);

            if (Number.isNaN(cantidad) || cantidad < 1) {
                found.cantidad = 1;
                this.value = '1';
            } else if (cantidad <= maxDisponible) {
                found.cantidad = cantidad;
            } else {
                found.cantidad = maxDisponible;
                this.value = String(maxDisponible);
                notifyUser('No hay suficiente stock disponible', 'danger');
            }

            renderizarCarrito();
            actualizarCarrito();
        });

        const increaseBtn = document.createElement('button');
        increaseBtn.type = 'button';
        increaseBtn.className = 'btn btn-sm btn-outline-dark quantity-control aumentar';
        increaseBtn.dataset.id = item.id;
        increaseBtn.setAttribute('aria-label', 'Aumentar cantidad de ' + item.nombre);
        increaseBtn.textContent = '+';
        increaseBtn.addEventListener('click', function () {
            const found = carrito.find(entry => entry.id === item.id);
            if (!found) {
                return;
            }
            if (found.cantidad < found.disponibles) {
                found.cantidad++;
            } else {
                notifyUser('No hay suficiente stock disponible', 'danger');
            }
            renderizarCarrito();
            actualizarCarrito();
        });

        const deleteBtn = document.createElement('button');
        deleteBtn.type = 'button';
        deleteBtn.className = 'btn btn-sm btn-outline-danger ms-2 eliminar';
        deleteBtn.dataset.id = item.id;
        deleteBtn.setAttribute('aria-label', 'Eliminar ' + item.nombre);

        const trashIcon = document.createElement('i');
        trashIcon.className = 'bi bi-trash';
        trashIcon.setAttribute('aria-hidden', 'true');
        deleteBtn.appendChild(trashIcon);

        deleteBtn.addEventListener('click', function () {
            carrito = carrito.filter(entry => entry.id !== item.id);
            renderizarCarrito();
            actualizarCarrito();
        });

        controls.append(decreaseBtn, qtyInput, increaseBtn, deleteBtn);
        topRow.append(infoWrapper, controls);

        const totalRow = document.createElement('div');
        totalRow.className = 'text-end mt-2';

        const totalStrong = document.createElement('strong');
        totalStrong.className = 'av-price';
        totalStrong.textContent = 'Total: ' + formatCop(item.precio * item.cantidad);
        totalRow.appendChild(totalStrong);

        cardBody.append(topRow, totalRow);
        card.appendChild(cardBody);
        return card;
    }

    function renderizarCarrito() {
        if (!listaCarrito) {
            return;
        }
        const fragment = document.createDocumentFragment();
        carrito.forEach(item => {
            fragment.appendChild(buildCartItemCard(item));
        });
        listaCarrito.replaceChildren(fragment);
    }

    botonesAgregar.forEach(boton => {
        boton.addEventListener('click', function () {
            const id = String(this.getAttribute('data-id') ?? '').trim();
            const nombre = String(this.getAttribute('data-name') ?? 'Producto');
            const precio = parseFloat(this.getAttribute('data-price')) || 0;
            const imagen = sanitizeImageUrl(this.getAttribute('data-image'));
            const disponibles = parseInt(this.getAttribute('data-quantity'), 10) || 0;

            if (!id || disponibles <= 0) {
                notifyUser('Este producto se encuentra agotado', 'danger');
                return;
            }

            const itemExistente = carrito.find(item => item.id === id);

            if (itemExistente) {
                itemExistente.disponibles = disponibles;
                if (itemExistente.cantidad < disponibles) {
                    itemExistente.cantidad++;
                } else {
                    notifyUser('No hay suficiente stock disponible', 'danger');
                    return;
                }
            } else {
                carrito.push({
                    id,
                    nombre,
                    precio,
                    imagen,
                    disponibles,
                    cantidad: 1
                });
            }

            const offcanvasEl = document.getElementById('offcanvasCart');
            if (offcanvasEl && typeof bootstrap !== 'undefined') {
                const offcanvasCart = bootstrap.Offcanvas.getOrCreateInstance(offcanvasEl);
                offcanvasCart.show();
            }

            renderizarCarrito();
            actualizarCarrito();
        });
    });

    if (btnPagar) {
        btnPagar.addEventListener('click', function () {
            if (carrito.length === 0) {
                notifyUser('No hay productos en el carrito', 'danger');
                return;
            }

            guardarCarritoEnSesion();
            window.location.href = '/pago';
        });
    }

    renderizarCarrito();
    actualizarCarrito();
});
