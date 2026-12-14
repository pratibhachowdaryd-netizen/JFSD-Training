package com.ridehailing.api.controller;

import com.ridehailing.api.dto.LocationResponseDto;
import com.ridehailing.api.dto.ReportDtos.VehicleTypeResponse;
import com.ridehailing.api.service.RideEngineFacade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Catalog")
public class CatalogController {
    private final RideEngineFacade facade;

    public CatalogController(RideEngineFacade facade) {
        this.facade = facade;
    }

    @GetMapping("/vehicles/types")
    @Operation(summary = "List available vehicle types",
            description = "Returns all vehicle categories with rate cards, capacities, speeds, and cancellation/no-show fees.")
    public List<VehicleTypeResponse> getVehicleTypes() {
        return facade.getVehicleTypes();
    }

    @GetMapping("/locations")
    @Operation(summary = "List Chennai Metro landmarks",
            description = "Returns predefined ChennaiPlaces coordinates that can be referenced by name in ride requests.")
    public List<LocationResponseDto> getLocations() {
        return facade.getKnownLocations();
    }
}
