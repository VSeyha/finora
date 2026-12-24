package com.finora.category;

import com.finora.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryDtos.CategoryResponse> listCategories(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) CategoryType type,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return categoryService.listCategories(currentUser.id(), type, includeArchived);
    }

    @PostMapping
    public ResponseEntity<CategoryDtos.CategoryResponse> createCategory(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CategoryDtos.CreateCategoryRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryService.createCategory(currentUser.id(), request));
    }

    @PatchMapping("/{id}")
    public CategoryDtos.CategoryResponse updateCategory(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody CategoryDtos.UpdateCategoryRequest request
    ) {
        return categoryService.updateCategory(currentUser.id(), id, request);
    }

    @PostMapping("/{id}/archive")
    public CategoryDtos.CategoryResponse archiveCategory(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        return categoryService.archiveCategory(currentUser.id(), id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCategory(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID id
    ) {
        categoryService.deleteCategory(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
