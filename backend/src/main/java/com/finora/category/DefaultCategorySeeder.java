package com.finora.category;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class DefaultCategorySeeder {

    private final CategoryRepository categoryRepository;

    public DefaultCategorySeeder(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    /**
     * Seeds the predefined income and expense categories specified in SRS FR-04-001.
     */
    public void seedForUser(UUID userId) {
        List<Category> defaults = List.of(
                // Default Expense Categories (10)
                Category.defaultOf(userId, "Food & Dining", CategoryType.EXPENSE, "utensils", "#0EA5E9"),
                Category.defaultOf(userId, "Transportation", CategoryType.EXPENSE, "car", "#6366F1"),
                Category.defaultOf(userId, "Housing", CategoryType.EXPENSE, "home", "#059669"),
                Category.defaultOf(userId, "Utilities", CategoryType.EXPENSE, "zap", "#F59E0B"),
                Category.defaultOf(userId, "Shopping", CategoryType.EXPENSE, "shopping-bag", "#EC4899"),
                Category.defaultOf(userId, "Healthcare", CategoryType.EXPENSE, "heart-pulse", "#EF4444"),
                Category.defaultOf(userId, "Education", CategoryType.EXPENSE, "graduation-cap", "#8B5CF6"),
                Category.defaultOf(userId, "Entertainment", CategoryType.EXPENSE, "film", "#14B8A6"),
                Category.defaultOf(userId, "Travel", CategoryType.EXPENSE, "plane", "#3B82F6"),
                Category.defaultOf(userId, "Other", CategoryType.EXPENSE, "tag", "#94A3B8"),

                // Default Income Categories (6)
                Category.defaultOf(userId, "Salary", CategoryType.INCOME, "briefcase", "#059669"),
                Category.defaultOf(userId, "Freelance", CategoryType.INCOME, "laptop", "#10B981"),
                Category.defaultOf(userId, "Business", CategoryType.INCOME, "building-2", "#0D9488"),
                Category.defaultOf(userId, "Investment Income", CategoryType.INCOME, "trending-up", "#0284C7"),
                Category.defaultOf(userId, "Gift", CategoryType.INCOME, "gift", "#8B5CF6"),
                Category.defaultOf(userId, "Other", CategoryType.INCOME, "plus-circle", "#64748B")
        );
        categoryRepository.saveAll(defaults);
    }
}
