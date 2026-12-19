package com.orderprocessing.service;

import com.orderprocessing.dto.request.AssignCategoryRequest;
import com.orderprocessing.dto.request.CreateProductRequest;
import com.orderprocessing.dto.request.UpdateProductPriceRequest;
import com.orderprocessing.dto.request.UpdateProductRequest;
import com.orderprocessing.dto.request.UpdateProductStatusRequest;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.dto.response.ProductResponse;
import org.springframework.data.domain.Pageable;

public interface ProductService {

    PagedResponse<ProductResponse> listEnabledProducts(Long categoryId, Pageable pageable);

    ProductResponse getEnabledProduct(Long productId);

    PagedResponse<ProductResponse> listAllProducts(Long categoryId, Pageable pageable);

    ProductResponse getProductForAdmin(Long productId);

    ProductResponse createProduct(CreateProductRequest request);

    ProductResponse updateProduct(Long productId, UpdateProductRequest request);

    ProductResponse updatePrice(Long productId, UpdateProductPriceRequest request);

    ProductResponse updateStatus(Long productId, UpdateProductStatusRequest request);

    ProductResponse assignCategory(Long productId, AssignCategoryRequest request);
}
