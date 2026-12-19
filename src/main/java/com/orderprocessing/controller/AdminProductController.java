package com.orderprocessing.controller;

import com.orderprocessing.dto.request.AssignCategoryRequest;
import com.orderprocessing.dto.request.CreateProductRequest;
import com.orderprocessing.dto.request.UpdateProductPriceRequest;
import com.orderprocessing.dto.request.UpdateProductRequest;
import com.orderprocessing.dto.request.UpdateProductStatusRequest;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.dto.response.ProductResponse;
import com.orderprocessing.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<ProductResponse>> listAllProducts(
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(productService.listAllProducts(categoryId, pageable));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable("productId") Long productId) {
        return ResponseEntity.ok(productService.getProductForAdmin(productId));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request));
    }

    @PutMapping("/{productId}")
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable("productId") Long productId,
                                                         @Valid @RequestBody UpdateProductRequest request) {
        return ResponseEntity.ok(productService.updateProduct(productId, request));
    }

    @PatchMapping("/{productId}/price")
    public ResponseEntity<ProductResponse> updatePrice(@PathVariable("productId") Long productId,
                                                       @Valid @RequestBody UpdateProductPriceRequest request) {
        return ResponseEntity.ok(productService.updatePrice(productId, request));
    }

    @PatchMapping("/{productId}/status")
    public ResponseEntity<ProductResponse> updateStatus(@PathVariable("productId") Long productId,
                                                        @Valid @RequestBody UpdateProductStatusRequest request) {
        return ResponseEntity.ok(productService.updateStatus(productId, request));
    }

    @PatchMapping("/{productId}/category")
    public ResponseEntity<ProductResponse> assignCategory(@PathVariable("productId") Long productId,
                                                          @Valid @RequestBody AssignCategoryRequest request) {
        return ResponseEntity.ok(productService.assignCategory(productId, request));
    }
}
