package tn.esprit.pharmap.drugcatalog.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmap.drugcatalog.dto.CategoryRequest;
import tn.esprit.pharmap.drugcatalog.dto.CategoryResponse;
import tn.esprit.pharmap.drugcatalog.entity.Category;
import tn.esprit.pharmap.drugcatalog.repository.CategoryRepository;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Slf4j
public class CategoryService {

    private final CategoryRepository categoryRepository;

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Category findEntityById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Category not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        return toResponse(findEntityById(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new IllegalArgumentException("Category with name '" + request.name() + "' already exists");
        }
        Category category = Category.builder()
                .name(request.name().trim())
                .build();
        Category saved = categoryRepository.save(category);
        log.info("Created drug category: {} (id: {})", saved.getName(), saved.getId());
        return toResponse(saved);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = findEntityById(id);
        category.setName(request.name().trim());
        Category updated = categoryRepository.save(category);
        log.info("Updated drug category id={}", id);
        return toResponse(updated);
    }

    @Transactional
    public void delete(Long id) {
        Category category = findEntityById(id);
        categoryRepository.delete(category);
        log.info("Deleted drug category id={}", id);
    }

    private CategoryResponse toResponse(Category category) {
        int count = category.getDrugs() != null ? category.getDrugs().size() : 0;
        return new CategoryResponse(category.getId(), category.getName(), count);
    }
}
