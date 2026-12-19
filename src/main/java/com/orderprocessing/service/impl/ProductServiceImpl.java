package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.AssignCategoryRequest;
import com.orderprocessing.dto.request.CreateProductRequest;
import com.orderprocessing.dto.request.UpdateProductPriceRequest;
import com.orderprocessing.dto.request.UpdateProductRequest;
import com.orderprocessing.dto.request.UpdateProductStatusRequest;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.dto.response.ProductResponse;
import com.orderprocessing.entity.Category;
import com.orderprocessing.entity.Inventory;
import com.orderprocessing.entity.Product;
import com.orderprocessing.exception.DuplicateResourceException;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.CategoryRepository;
import com.orderprocessing.repository.ProductRepository;
import com.orderprocessing.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final DtoMapper dtoMapper;

    public ProductServiceImpl(ProductRepository productRepository,
                              CategoryRepository categoryRepository,
                              DtoMapper dtoMapper) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ProductResponse> listEnabledProducts(Long categoryId, Pageable pageable) {
        Page<Product> page;
        if (categoryId != null) {
            ensureCategoryExists(categoryId);
            page = productRepository.findByEnabledTrueAndCategoryId(categoryId, pageable);
        } else {
            page = productRepository.findByEnabledTrue(pageable);
        }
        return PagedResponse.from(page.map(dtoMapper::toProductResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getEnabledProduct(Long productId) {
        Product product = productRepository.findWithDetailsByIdAndEnabledTrue(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + productId));
        return dtoMapper.toProductResponse(product);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ProductResponse> listAllProducts(Long categoryId, Pageable pageable) {
        Page<Product> page;
        if (categoryId != null) {
            ensureCategoryExists(categoryId);
            page = productRepository.findByCategoryId(categoryId, pageable);
        } else {
            page = productRepository.findAllBy(pageable);
        }
        return PagedResponse.from(page.map(dtoMapper::toProductResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductForAdmin(Long productId) {
        return dtoMapper.toProductResponse(findProductWithDetails(productId));
    }

    @Override
    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        String normalizedSku = request.sku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new DuplicateResourceException("Product with SKU '" + normalizedSku + "' already exists");
        }
        Category category = findCategory(request.categoryId());
        boolean enabled = request.enabled() == null || request.enabled();

        Product product = new Product(
                normalizedSku,
                request.name().trim(),
                normalizeNullable(request.description()),
                request.price().setScale(2, RoundingMode.HALF_UP),
                category,
                enabled
        );
        Inventory inventory = new Inventory(product, request.initialQuantity());
        product.attachInventory(inventory);

        Product saved = productRepository.save(product);
        return dtoMapper.toProductResponse(saved);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long productId, UpdateProductRequest request) {
        Product product = findProductWithDetails(productId);
        String normalizedSku = request.sku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCaseAndIdNot(normalizedSku, productId)) {
            throw new DuplicateResourceException("Product with SKU '" + normalizedSku + "' already exists");
        }
        Category category = findCategory(request.categoryId());

        product.setSku(normalizedSku);
        product.setName(request.name().trim());
        product.setDescription(normalizeNullable(request.description()));
        product.setPrice(request.price().setScale(2, RoundingMode.HALF_UP));
        product.setCategory(category);
        product.setEnabled(request.enabled());

        return dtoMapper.toProductResponse(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse updatePrice(Long productId, UpdateProductPriceRequest request) {
        Product product = findProductWithDetails(productId);
        product.setPrice(request.price().setScale(2, RoundingMode.HALF_UP));
        return dtoMapper.toProductResponse(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse updateStatus(Long productId, UpdateProductStatusRequest request) {
        Product product = findProductWithDetails(productId);
        product.setEnabled(request.enabled());
        return dtoMapper.toProductResponse(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductResponse assignCategory(Long productId, AssignCategoryRequest request) {
        Product product = findProductWithDetails(productId);
        Category category = findCategory(request.categoryId());
        product.setCategory(category);
        return dtoMapper.toProductResponse(productRepository.save(product));
    }

    private Product findProductWithDetails(Long productId) {
        return productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + productId));
    }

    private Category findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + categoryId));
    }

    private void ensureCategoryExists(Long categoryId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new ResourceNotFoundException("Category not found with id: " + categoryId);
        }
    }

    private String normalizeNullable(String value) {
        return value == null ? null : value.trim();
    }
}
