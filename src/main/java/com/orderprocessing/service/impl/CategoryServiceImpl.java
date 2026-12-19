package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.CategoryRequest;
import com.orderprocessing.dto.response.CategoryResponse;
import com.orderprocessing.entity.Category;
import com.orderprocessing.exception.ConflictException;
import com.orderprocessing.exception.DuplicateResourceException;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.CategoryRepository;
import com.orderprocessing.repository.ProductRepository;
import com.orderprocessing.service.CategoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final DtoMapper dtoMapper;

    public CategoryServiceImpl(CategoryRepository categoryRepository,
                               ProductRepository productRepository,
                               DtoMapper dtoMapper) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categoryRepository.findAllByOrderByNameAsc().stream()
                .map(dtoMapper::toCategoryResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getCategory(Long categoryId) {
        return dtoMapper.toCategoryResponse(findCategory(categoryId));
    }

    @Override
    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Category with name '" + name + "' already exists");
        }
        Category category = new Category(name, normalizeNullable(request.description()));
        return dtoMapper.toCategoryResponse(categoryRepository.save(category));
    }

    @Override
    @Transactional
    public CategoryResponse updateCategory(Long categoryId, CategoryRequest request) {
        Category category = findCategory(categoryId);
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, categoryId)) {
            throw new DuplicateResourceException("Category with name '" + name + "' already exists");
        }
        category.setName(name);
        category.setDescription(normalizeNullable(request.description()));
        return dtoMapper.toCategoryResponse(categoryRepository.save(category));
    }

    @Override
    @Transactional
    public void deleteCategory(Long categoryId) {
        Category category = findCategory(categoryId);
        if (productRepository.existsByCategoryId(categoryId)) {
            throw new ConflictException("Cannot delete category '" + category.getName() + "' because products are assigned to it");
        }
        categoryRepository.delete(category);
    }

    private Category findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + categoryId));
    }

    private String normalizeNullable(String value) {
        return value == null ? null : value.trim();
    }
}
