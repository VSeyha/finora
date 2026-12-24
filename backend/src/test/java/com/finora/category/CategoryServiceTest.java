package com.finora.category;

import com.finora.common.error.FinoraException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock private CategoryRepository categoryRepository;
    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryRepository);
    }

    @Test
    void createCategoryRejectsDuplicateActiveName() {
        UUID userId = UUID.randomUUID();
        when(categoryRepository.existsByUserIdAndTypeAndNameIgnoreCaseAndArchivedFalse(userId, CategoryType.EXPENSE, "Coffee"))
                .thenReturn(true);

        assertThatThrownBy(() -> categoryService.createCategory(
                userId, new CategoryDtos.CreateCategoryRequest("Coffee", CategoryType.EXPENSE, "coffee", "#059669")
        ))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void archiveCategoryMarksArchived() {
        UUID userId = UUID.randomUUID();
        UUID catId = UUID.randomUUID();
        Category cat = new Category();
        cat.setId(catId);
        cat.setUserId(userId);
        cat.setName("Coffee");
        cat.setType(CategoryType.EXPENSE);

        when(categoryRepository.findByIdAndUserId(catId, userId)).thenReturn(Optional.of(cat));
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        var res = categoryService.archiveCategory(userId, catId);
        assertThat(res.archived()).isTrue();
    }

    @Test
    void deleteCategoryBlocksWhenReferencedByTransactions() {
        UUID userId = UUID.randomUUID();
        UUID catId = UUID.randomUUID();
        Category cat = new Category();
        cat.setId(catId);
        cat.setUserId(userId);

        when(categoryRepository.findByIdAndUserId(catId, userId)).thenReturn(Optional.of(cat));
        when(categoryRepository.hasAnyTransactions(catId)).thenReturn(true);

        assertThatThrownBy(() -> categoryService.deleteCategory(userId, catId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(categoryRepository, never()).delete(any());
    }
}
