package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.dto.ProductDto;
import com.proyectoUltimo.Proyecto.dto.ProductResponseDto;
import com.proyectoUltimo.Proyecto.exception.ResourceInUseException;
import com.proyectoUltimo.Proyecto.exception.ResourceNotFoundException;
import com.proyectoUltimo.Proyecto.model.Product;
import com.proyectoUltimo.Proyecto.repository.ProductsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Default implementation of {@link ProductService} enforcing image rollback cleanup,
 * database-before-filesystem deletion ordering, and safe stock adjustments.
 */
@Service
public class ProductServiceImpl implements ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductServiceImpl.class);

    private static final String PRODUCT_NOT_FOUND_MESSAGE = "Producto no encontrado.";
    private static final String PRODUCT_IN_USE_MESSAGE =
            "No se puede eliminar el producto porque está asociado a pedidos existentes.";
    private static final String INVALID_QUANTITY_MESSAGE = "La cantidad debe ser al menos 1.";
    private static final String STOCK_OVERFLOW_MESSAGE = "La cantidad solicitada supera el límite permitido.";
    private static final String INSUFFICIENT_STOCK_MESSAGE = "No hay suficiente stock disponible para reducir.";

    private final ProductsRepository productsRepository;
    private final ImageService imageService;

    public ProductServiceImpl(ProductsRepository productsRepository, ImageService imageService) {
        this.productsRepository = productsRepository;
        this.imageService = imageService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findAllAscendingById() {
        return productsRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findAllDescendingById() {
        return productsRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponseDto> findAllResponsesDescendingById() {
        return findAllDescendingById().stream()
                .map(ProductResponseDto::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Product getById(int id) {
        return productsRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(PRODUCT_NOT_FOUND_MESSAGE));
    }

    @Override
    @Transactional
    public Product createProduct(ProductDto dto, MultipartFile image) {
        String uploadedImage = null;
        if (image != null && !image.isEmpty()) {
            uploadedImage = imageService.save(image);
            dto.setImageFile(uploadedImage);
        }

        Product product = new Product();
        product.setName(dto.getName());
        product.setBrand(dto.getBrand());
        product.setCategory(dto.getCategory());
        product.setPrice(dto.getPrice());
        product.setDescription(dto.getDescription());
        product.setCreatedAt(LocalDateTime.now());
        product.setImageFileName(uploadedImage != null ? uploadedImage : dto.getImageFile());
        product.setQuantity(dto.getQuantity());

        try {
            Product saved = productsRepository.save(product);
            return saved != null ? saved : product;
        } catch (RuntimeException ex) {
            if (uploadedImage != null) {
                cleanupUploadedImage(uploadedImage, "create failure", null);
            }
            throw ex;
        }
    }

    @Override
    @Transactional
    public Product updateProduct(int id, ProductDto dto, MultipartFile image) {
        Product product = getById(id);

        String oldImageFileName = product.getImageFileName();
        String newImageFileName = null;
        if (image != null && !image.isEmpty()) {
            newImageFileName = imageService.save(image);
        }

        product.setName(dto.getName());
        product.setBrand(dto.getBrand());
        product.setCategory(dto.getCategory());
        product.setPrice(dto.getPrice());
        product.setDescription(dto.getDescription());
        product.setQuantity(dto.getQuantity());
        if (newImageFileName != null) {
            product.setImageFileName(newImageFileName);
        }

        Product saved;
        try {
            saved = productsRepository.save(product);
        } catch (RuntimeException ex) {
            if (newImageFileName != null) {
                cleanupUploadedImage(newImageFileName, "update failure", id);
            }
            throw ex;
        }

        if (newImageFileName != null && oldImageFileName != null && !oldImageFileName.equals(newImageFileName)) {
            try {
                imageService.delete(oldImageFileName);
            } catch (RuntimeException ex) {
                log.warn("Product id={} updated, but failed to delete replaced image '{}': {}",
                        id, oldImageFileName, ex.getMessage());
            }
        }

        return saved != null ? saved : product;
    }

    @Override
    @Transactional
    public void deleteProduct(int id) {
        Product product = getById(id);
        String imageFileName = product.getImageFileName();

        try {
            productsRepository.delete(product);
            productsRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            log.warn("Cannot delete product id={} due to existing order references: {}", id, ex.getMessage());
            throw new ResourceInUseException(PRODUCT_IN_USE_MESSAGE, ex);
        }

        try {
            imageService.delete(imageFileName);
        } catch (RuntimeException ex) {
            log.warn("Product id={} deleted from database, but failed to delete image '{}': {}",
                    id, imageFileName, ex.getMessage());
        }
    }

    @Override
    @Transactional
    public Product increaseStock(int id, Integer cantidad) {
        if (cantidad == null || cantidad < 1) {
            throw new IllegalArgumentException(INVALID_QUANTITY_MESSAGE);
        }

        Product product = getById(id);
        int currentStock = product.getQuantity() != null ? product.getQuantity() : 0;
        long updatedStock = (long) currentStock + cantidad;
        if (updatedStock > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(STOCK_OVERFLOW_MESSAGE);
        }

        product.setQuantity((int) updatedStock);
        Product saved = productsRepository.save(product);
        return saved != null ? saved : product;
    }

    @Override
    @Transactional
    public Product decreaseStock(int id, Integer cantidad) {
        if (cantidad == null || cantidad < 1) {
            throw new IllegalArgumentException(INVALID_QUANTITY_MESSAGE);
        }

        Product product = getById(id);
        int currentStock = product.getQuantity() != null ? product.getQuantity() : 0;
        if (cantidad > currentStock) {
            throw new IllegalArgumentException(INSUFFICIENT_STOCK_MESSAGE);
        }

        product.setQuantity(currentStock - cantidad);
        Product saved = productsRepository.save(product);
        return saved != null ? saved : product;
    }

    private void cleanupUploadedImage(String imagePath, String reason, Integer productId) {
        try {
            imageService.delete(imagePath);
        } catch (RuntimeException cleanupEx) {
            log.warn("Failed to clean up uploaded image '{}' after {} for product id={}: {}",
                    imagePath, reason, productId, cleanupEx.getMessage());
        }
    }
}
