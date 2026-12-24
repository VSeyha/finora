package com.finora.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class CategoryDtos {

    private CategoryDtos() {}

    public record CreateCategoryRequest(
            @NotBlank(message = "Category name is required")
            @Size(min = 1, max = 80, message = "Category name must be between 1 and 80 characters")
            String name,

            @NotNull(message = "Category type is required")
            CategoryType type,

            @NotBlank(message = "Icon is required")
            @Size(max = 64)
            String icon,

            @NotBlank(message = "Color is required")
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a 6-digit hex code like #059669")
            String color
    ) {}

    public record UpdateCategoryRequest(
            @Size(min = 1, max = 80, message = "Category name must be between 1 and 80 characters")
            String name,

            @Size(max = 64)
            String icon,

            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a 6-digit hex code like #059669")
            String color
    ) {}

    public record CategoryResponse(
            UUID id,
            String name,
            CategoryType type,
            String icon,
            String color,
            boolean defaultCategory,
            boolean archived
    ) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(
                    c.getId(),
                    c.getName(),
                    c.getType(),
                    c.getIcon(),
                    c.getColor(),
                    c.isDefaultCategory(),
                    c.isArchived()
            );
        }
    }
}
