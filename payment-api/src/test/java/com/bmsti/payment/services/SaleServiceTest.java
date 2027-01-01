package com.bmsti.payment.services;

import com.bmsti.payment.dto.ProductSaleDTO;
import com.bmsti.payment.dto.SaleDTO;
import com.bmsti.payment.entity.ProductSale;
import com.bmsti.payment.entity.Sale;
import com.bmsti.payment.exceptions.ResourceNotFoundException;
import com.bmsti.payment.repository.ProductSaleRepository;
import com.bmsti.payment.repository.SaleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaleServiceTest {

    private static final Date DATE = new Date(0);

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private ProductSaleRepository productSaleRepository;

    @InjectMocks
    private SaleService saleService;

    @Test
    void createSavesSaleAndItsProducts() {
        Sale savedSale = new Sale(1L, DATE, null, 25.0);
        when(saleRepository.save(any())).thenReturn(savedSale);
        when(productSaleRepository.save(any())).thenAnswer(invocation -> {
            ProductSale productSale = invocation.getArgument(0);
            productSale.setId(productSale.getProductId() * 10);
            return productSale;
        });

        SaleDTO created = saleService.create(new SaleDTO(null, DATE,
                List.of(new ProductSaleDTO(null, 7L, 3), new ProductSaleDTO(null, 8L, 1)), 25.0));

        ArgumentCaptor<Sale> sale = ArgumentCaptor.forClass(Sale.class);
        verify(saleRepository).save(sale.capture());
        assertThat(sale.getValue().getId()).isNull();
        assertThat(sale.getValue().getDate()).isEqualTo(DATE);
        assertThat(sale.getValue().getTotal()).isEqualTo(25.0);

        ArgumentCaptor<ProductSale> products = ArgumentCaptor.forClass(ProductSale.class);
        verify(productSaleRepository, times(2)).save(products.capture());
        assertThat(products.getAllValues()).extracting(ProductSale::getProductId).containsExactly(7L, 8L);
        assertThat(products.getAllValues()).extracting(ProductSale::getAmount).containsExactly(3, 1);
        assertThat(products.getAllValues()).allSatisfy(p -> assertThat(p.getSale()).isSameAs(savedSale));

        assertThat(created.getId()).isEqualTo(1L);
        assertThat(created.getDate()).isEqualTo(DATE);
        assertThat(created.getTotal()).isEqualTo(25.0);
        assertThat(created.getProducts())
                .containsExactly(new ProductSaleDTO(70L, 7L, 3), new ProductSaleDTO(80L, 8L, 1));
    }

    @Test
    void createDoesNotSaveProductsWhenSaleFails() {
        when(saleRepository.save(any())).thenThrow(new IllegalStateException("database down"));

        assertThatThrownBy(() -> saleService.create(
                new SaleDTO(null, DATE, List.of(new ProductSaleDTO(null, 7L, 3)), 25.0)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(productSaleRepository);
    }

    @Test
    void findAllReturnsConvertedPage() {
        Pageable pageable = PageRequest.of(1, 2);
        when(saleRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(sale()), pageable, 3));

        Page<SaleDTO> page = saleService.findAll(pageable);

        assertThat(page.getContent()).extracting(SaleDTO::getId).containsExactly(1L);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getNumber()).isEqualTo(1);
    }

    @Test
    void findByIdReturnsSaleWithProducts() {
        when(saleRepository.findById(1L)).thenReturn(Optional.of(sale()));

        SaleDTO found = saleService.findById(1L);

        assertThat(found.getId()).isEqualTo(1L);
        assertThat(found.getDate()).isEqualTo(DATE);
        assertThat(found.getTotal()).isEqualTo(25.0);
        assertThat(found.getProducts()).containsExactly(new ProductSaleDTO(2L, 7L, 3));
    }

    @Test
    void findByIdRejectsUnknownSale() {
        when(saleRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> saleService.findById(9L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("No sale found for the ID 9");
    }

    private static Sale sale() {
        Sale sale = new Sale(1L, DATE, null, 25.0);
        sale.setProducts(List.of(new ProductSale(2L, 7L, 3, sale)));
        return sale;
    }

}
