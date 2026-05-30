package com.saleserp.order.controller;

import com.saleserp.order.dto.ApiResponse;
import com.saleserp.order.dto.CreateCustomerRequest;
import com.saleserp.order.dto.CustomerResponse;
import com.saleserp.order.service.CustomerService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerResponse>>> getCustomers() {
        return ResponseEntity.ok(ApiResponse.success("Customers fetched", customerService.getCustomers()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CustomerResponse>> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request
    ) {
        CustomerResponse customer = customerService.createCustomer(request);
        return ResponseEntity.created(URI.create("/customers/" + customer.id()))
                .body(ApiResponse.success("Customer created", customer));
    }
}
