package com.gobito.inventory.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.gobito.inventory.dto.CustomerCatalogueResponse;
import com.gobito.inventory.service.InventoryLotService;

@RestController
@RequestMapping("/api/catalogue")
public class CustomerCatalogueController {

    private final InventoryLotService inventoryLotService;

    public CustomerCatalogueController(
            InventoryLotService inventoryLotService) {
        this.inventoryLotService = inventoryLotService;
    }

    @GetMapping
    public ResponseEntity<List<CustomerCatalogueResponse>> getCatalogue() {

        List<CustomerCatalogueResponse> catalogue =
                inventoryLotService.getCustomerCatalogue();

        return ResponseEntity.ok(catalogue);
    }
}
