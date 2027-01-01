package com.bmsti.payment.controller;

import com.bmsti.payment.dto.SaleDTO;
import com.bmsti.payment.dto.ProductSaleDTO;
import com.bmsti.payment.exceptions.ResourceNotFoundException;
import com.bmsti.payment.jwt.JwtTokenProvider;
import com.bmsti.payment.services.SaleService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SaleController.class,
        properties = {"eureka.client.enabled=false", "security.jwt.token.secret-key=" + SaleControllerTest.SECRET})
@Import(JwtTokenProvider.class)
class SaleControllerTest {

    static final String SECRET = "test-secret";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SaleService saleService;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/sales/1")).andExpect(status().isForbidden());

        verifyNoInteractions(saleService);
    }

    @Test
    void rejectsRequestWithInvalidToken() throws Exception {
        mockMvc.perform(get("/sales/1").header("Authorization", "Bearer invalid"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(saleService);
    }

    @Test
    void findByIdReturnsSaleWithSelfLink() throws Exception {
        when(saleService.findById(1L)).thenReturn(sale());

        perform(get("/sales/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.total").value(25.0))
                .andExpect(jsonPath("$.products[0].productId").value(7))
                .andExpect(jsonPath("$.products[0].amount").value(3))
                .andExpect(jsonPath("$._links.self.href", endsWith("/sales/1")));
    }

    @Test
    void unknownSaleReturnsNotFound() throws Exception {
        when(saleService.findById(9L)).thenThrow(new ResourceNotFoundException("No sale found for the ID 9"));

        perform(get("/sales/9")).andExpect(status().isNotFound());
    }

    @Test
    void findAllUsesDefaultPagination() throws Exception {
        when(saleService.findAll(any())).thenAnswer(invocation ->
                new PageImpl<>(List.of(sale()), invocation.getArgument(0), 1));

        perform(get("/sales"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.*[0].total").value(25.0))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        assertThat(requestedPage()).isEqualTo(PageRequest.of(0, 12, Sort.by(Sort.Direction.ASC, "date")));
    }

    @Test
    void findAllUsesRequestedPaginationAndOrder() throws Exception {
        when(saleService.findAll(any())).thenAnswer(invocation ->
                new PageImpl<>(List.of(), invocation.<Pageable>getArgument(0), 0));

        perform(get("/sales?page=2&limit=5&order=DESC")).andExpect(status().isOk());

        assertThat(requestedPage()).isEqualTo(PageRequest.of(2, 5, Sort.by(Sort.Direction.DESC, "date")));
    }

    @Test
    void createReturnsCreatedSaleWithSelfLink() throws Exception {
        when(saleService.create(any())).thenReturn(sale());

        perform(post("/sales").contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":0,\"products\":[{\"productId\":7,\"amount\":3}],\"total\":25.0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$._links.self.href", endsWith("/sales/1")));

        ArgumentCaptor<SaleDTO> captor = ArgumentCaptor.forClass(SaleDTO.class);
        verify(saleService).create(captor.capture());
        assertThat(captor.getValue().getDate()).isEqualTo(new Date(0));
        assertThat(captor.getValue().getTotal()).isEqualTo(25.0);
        assertThat(captor.getValue().getProducts()).containsExactly(new ProductSaleDTO(null, 7L, 3));
    }

    private static SaleDTO sale() {
        return new SaleDTO(1L, new Date(0), List.of(new ProductSaleDTO(2L, 7L, 3)), 25.0);
    }

    private Pageable requestedPage() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(saleService).findAll(captor.capture());
        return captor.getValue();
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        String token = Jwts.builder()
                .setSubject("user")
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(SignatureAlgorithm.HS256, SECRET.getBytes())
                .compact();
        return mockMvc.perform(request.accept(MediaType.APPLICATION_JSON).header("Authorization", "Bearer " + token));
    }

}
