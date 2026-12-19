package com.orderprocessing.controller;

import com.orderprocessing.dto.response.CategoryResponse;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.dto.response.ProductResponse;
import com.orderprocessing.service.CategoryService;
import com.orderprocessing.service.ProductService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CategoryService categoryService;
    private final ProductService productService;

    public CatalogController(CategoryService categoryService, ProductService productService) {
        this.categoryService = categoryService;
        this.productService = productService;
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryResponse>> getCategories() {
        return ResponseEntity.ok(categoryService.listCategories());
    }

    @GetMapping("/categories/{id}")
    public ResponseEntity<CategoryResponse> getCategoryById(@PathVariable("id") Long categoryId) {
        return ResponseEntity.ok(categoryService.getCategory(categoryId));
    }

    @GetMapping("/products")
    public ResponseEntity<PagedResponse<ProductResponse>> browseProducts(
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(productService.listEnabledProducts(categoryId, pageable));
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<ProductResponse> getProductDetails(@PathVariable("id") Long productId) {
        return ResponseEntity.ok(productService.getEnabledProduct(productId));
    }
}
