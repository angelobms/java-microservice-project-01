package com.bmsti.product.services;

import com.bmsti.product.dto.ProductDTO;
import com.bmsti.product.entity.Product;
import com.bmsti.product.exceptions.ResourceNotFoundException;
import com.bmsti.product.message.ProductSendMessage;
import com.bmsti.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductSendMessage productSendMessage;

    @InjectMocks
    private ProductService productService;

    @Test
    void createSavesProductAndPublishesIt() {
        when(productRepository.save(new Product(null, "Pen", 10, 2.5))).thenReturn(new Product(1L, "Pen", 10, 2.5));

        ProductDTO created = productService.create(new ProductDTO(null, "Pen", 10, 2.5));

        assertThat(created).isEqualTo(new ProductDTO(1L, "Pen", 10, 2.5));
        verify(productSendMessage).sendMessage(created);
    }

    @Test
    void createDoesNotPublishWhenSaveFails() {
        when(productRepository.save(any())).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> productService.create(new ProductDTO(null, "Pen", 10, 2.5)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(productSendMessage);
    }

    @Test
    void findAllReturnsConvertedPage() {
        Pageable pageable = PageRequest.of(1, 2);
        when(productRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(new Product(3L, "Pen", 10, 2.5)), pageable, 3));

        Page<ProductDTO> page = productService.findAll(pageable);

        assertThat(page.getContent()).containsExactly(new ProductDTO(3L, "Pen", 10, 2.5));
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getNumber()).isEqualTo(1);
    }

    @Test
    void findByIdReturnsProduct() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(new Product(1L, "Pen", 10, 2.5)));

        assertThat(productService.findById(1L)).isEqualTo(new ProductDTO(1L, "Pen", 10, 2.5));
    }

    @Test
    void findByIdRejectsUnknownProduct() {
        when(productRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(9L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("No product found for the ID 9");
    }

    @Test
    void updateSavesNewValues() {
        Product changed = new Product(1L, "Blue pen", 5, 3.0);
        when(productRepository.findById(1L)).thenReturn(Optional.of(new Product(1L, "Pen", 10, 2.5)));
        when(productRepository.save(changed)).thenReturn(changed);

        ProductDTO updated = productService.update(new ProductDTO(1L, "Blue pen", 5, 3.0));

        assertThat(updated).isEqualTo(new ProductDTO(1L, "Blue pen", 5, 3.0));
    }

    @Test
    void updateRejectsUnknownProduct() {
        when(productRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(new ProductDTO(9L, "Pen", 10, 2.5)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("No product found for the ID 9");
        verify(productRepository, never()).save(any());
    }

    @Test
    void deleteRemovesProduct() {
        Product product = new Product(1L, "Pen", 10, 2.5);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        productService.delete(1L);

        verify(productRepository).delete(product);
    }

    @Test
    void deleteRejectsUnknownProduct() {
        when(productRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.delete(9L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("No product found for the ID 9");
        verify(productRepository, never()).delete(any());
    }

}
