package com.bmsti.product.controller;

import com.bmsti.product.dto.ProductDTO;
import com.bmsti.product.exceptions.ResourceNotFoundException;
import com.bmsti.product.jwt.JwtTokenProvider;
import com.bmsti.product.services.ProductService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProductController.class,
        properties = {"eureka.client.enabled=false", "security.jwt.token.secret-key=" + ProductControllerTest.SECRET})
@Import(JwtTokenProvider.class)
class ProductControllerTest {

    static final String SECRET = "test-secret";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProductService productService;

    @Test
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/products/1")).andExpect(status().isForbidden());

        verifyNoInteractions(productService);
    }

    @Test
    void rejectsRequestWithInvalidToken() throws Exception {
        mockMvc.perform(get("/products/1").header("Authorization", "Bearer invalid"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productService);
    }

    @Test
    void findByIdReturnsProductWithSelfLink() throws Exception {
        when(productService.findById(1L)).thenReturn(new ProductDTO(1L, "Pen", 10, 2.5));

        perform(get("/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Pen"))
                .andExpect(jsonPath("$.stock").value(10))
                .andExpect(jsonPath("$.price").value(2.5))
                .andExpect(jsonPath("$._links.self.href", endsWith("/products/1")));
    }

    @Test
    void unknownProductReturnsBadRequestWithDetails() throws Exception {
        when(productService.findById(9L)).thenThrow(new ResourceNotFoundException("No product found for the ID 9"));

        perform(get("/products/9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No product found for the ID 9"))
                .andExpect(jsonPath("$.details").value("uri=/products/9"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void findAllUsesDefaultPagination() throws Exception {
        when(productService.findAll(any())).thenAnswer(invocation ->
                new PageImpl<>(List.of(new ProductDTO(1L, "Pen", 10, 2.5)), invocation.getArgument(0), 1));

        perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.*[0].name").value("Pen"))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        assertThat(requestedPage()).isEqualTo(PageRequest.of(0, 12, Sort.by(Sort.Direction.ASC, "name")));
    }

    @Test
    void findAllUsesRequestedPaginationAndOrder() throws Exception {
        when(productService.findAll(any())).thenAnswer(invocation ->
                new PageImpl<>(List.of(), invocation.<Pageable>getArgument(0), 0));

        perform(get("/products?page=2&limit=5&order=DESC")).andExpect(status().isOk());

        assertThat(requestedPage()).isEqualTo(PageRequest.of(2, 5, Sort.by(Sort.Direction.DESC, "name")));
    }

    @Test
    void createReturnsCreatedProductWithSelfLink() throws Exception {
        when(productService.create(new ProductDTO(null, "Pen", 10, 2.5)))
                .thenReturn(new ProductDTO(1L, "Pen", 10, 2.5));

        perform(post("/products").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Pen\",\"stock\":10,\"price\":2.5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$._links.self.href", endsWith("/products/1")));
    }

    @Test
    void updateReturnsUpdatedProductWithSelfLink() throws Exception {
        when(productService.update(new ProductDTO(1L, "Blue pen", 5, 3.0)))
                .thenReturn(new ProductDTO(1L, "Blue pen", 5, 3.0));

        perform(put("/products").contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":1,\"name\":\"Blue pen\",\"stock\":5,\"price\":3.0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Blue pen"))
                .andExpect(jsonPath("$._links.self.href", endsWith("/products/1")));
    }

    @Test
    void deleteRemovesProduct() throws Exception {
        perform(delete("/products/1")).andExpect(status().isOk());

        verify(productService).delete(1L);
    }

    @Test
    void deleteUnknownProductReturnsBadRequest() throws Exception {
        doThrow(new ResourceNotFoundException("No product found for the ID 9")).when(productService).delete(9L);

        perform(delete("/products/9")).andExpect(status().isBadRequest());
    }

    private Pageable requestedPage() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(productService).findAll(captor.capture());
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
