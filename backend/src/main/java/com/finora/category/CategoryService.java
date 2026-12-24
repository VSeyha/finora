package com.finora.category;

import com.finora.common.error.FinoraException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryDtos.CategoryResponse> listCategories(UUID userId, CategoryType type, boolean includeArchived) {
        List<Category> list;
        if (type != null) {
            list = includeArchived
                    ? categoryRepository.findByUserIdAndTypeOrderByArchivedAscNameAsc(userId, type)
                    : categoryRepository.findByUserIdAndTypeAndArchivedFalseOrderByNameAsc(userId, type);
        } else {
            list = includeArchived
                    ? categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)
                    : categoryRepository.findByUserIdAndArchivedFalseOrderByTypeAscNameAsc(userId);
        }
        return list.stream().map(CategoryDtos.CategoryResponse::from).toList();
    }

    @Transactional
    public CategoryDtos.CategoryResponse createCategory(UUID userId, CategoryDtos.CreateCategoryRequest request) {
        String trimmedName = request.name().trim();
        if (categoryRepository.existsByUserIdAndTypeAndNameIgnoreCaseAndArchivedFalse(userId, request.type(), trimmedName)) {
            throw FinoraException.conflict("category-already-exists", "An active category with this name already exists.");
        }

        Category category = new Category();
        category.setUserId(userId);
        category.setName(trimmedName);
        category.setType(request.type());
        category.setIcon(request.icon().trim());
        category.setColor(request.color().trim());
        category.setDefaultCategory(false);
        return CategoryDtos.CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDtos.CategoryResponse updateCategory(UUID userId, UUID categoryId, CategoryDtos.UpdateCategoryRequest request) {
        Category category = findOwnedCategory(userId, categoryId);

        if (request.name() != null && !request.name().isBlank()) {
            String trimmedName = request.name().trim();
            if (!trimmedName.equalsIgnoreCase(category.getName())
                    && categoryRepository.existsByUserIdAndTypeAndNameIgnoreCaseAndArchivedFalse(userId, category.getType(), trimmedName)) {
                throw FinoraException.conflict("category-already-exists", "An active category with this name already exists.");
            }
            category.setName(trimmedName);
        }
        if (request.icon() != null && !request.icon().isBlank()) {
            category.setIcon(request.icon().trim());
        }
        if (request.color() != null && !request.color().isBlank()) {
            category.setColor(request.color().trim());
        }
        return CategoryDtos.CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDtos.CategoryResponse archiveCategory(UUID userId, UUID categoryId) {
        Category category = findOwnedCategory(userId, categoryId);
        if (!category.isArchived()) {
            category.setArchived(true);
            category = categoryRepository.save(category);
        }
        return CategoryDtos.CategoryResponse.from(category);
    }

    @Transactional
    public void deleteCategory(UUID userId, UUID categoryId) {
        Category category = findOwnedCategory(userId, categoryId);
        if (categoryRepository.hasAnyTransactions(category.getId())) {
            throw FinoraException.conflict(
                    "category-in-use",
                    "Categories referenced by existing transactions cannot be permanently deleted. Archive the category instead."
            );
        }
        categoryRepository.delete(category);
    }

    private Category findOwnedCategory(UUID userId, UUID categoryId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> FinoraException.notFound("category-not-found", "Category not found."));
    }
}
