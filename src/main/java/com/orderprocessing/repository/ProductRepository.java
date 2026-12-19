package com.orderprocessing.repository;

import com.orderprocessing.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    boolean existsByCategoryId(Long categoryId);

    @EntityGraph(attributePaths = {"category", "inventory"})
    Optional<Product> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"category", "inventory"})
    Optional<Product> findWithDetailsByIdAndEnabledTrue(Long id);

    @EntityGraph(attributePaths = {"category", "inventory"})
    Page<Product> findByEnabledTrue(Pageable pageable);

    @EntityGraph(attributePaths = {"category", "inventory"})
    Page<Product> findByEnabledTrueAndCategoryId(Long categoryId, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "inventory"})
    Page<Product> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"category", "inventory"})
    Page<Product> findByCategoryId(Long categoryId, Pageable pageable);
}
