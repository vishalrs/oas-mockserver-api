package com.example.oasmockserverapi.controllers;

import java.io.IOException;
import java.util.List;

import com.example.oasmockserverapi.model.Operation;
import com.example.oasmockserverapi.model.OperationResponse;
import com.example.oasmockserverapi.model.SpecificationResponse;
import com.example.oasmockserverapi.services.SpecificationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/mockserver-api/specifications")
public class SpecificationController {

    private final SpecificationService specificationService;

    public SpecificationController(SpecificationService specificationService) {
        this.specificationService = specificationService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SpecificationResponse> uploadSpecification(@RequestPart("file") MultipartFile file)
            throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(specificationService.uploadSpecification(file));
    }

    @GetMapping(value = "/{specificationId}/operations", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<Operation> listSpecificationOperations(
            @PathVariable("specificationId") String specificationId) throws IOException {
        return specificationService.listSpecificationOperations(specificationId);
    }

    @GetMapping(value = "/{specificationId}/operations/details", produces = MediaType.APPLICATION_JSON_VALUE)
    public OperationResponse getOperationDetails(@PathVariable("specificationId") String specificationId,
                                                  @RequestParam("operationId") String operationId) throws IOException {
        return specificationService.getOperationDetails(specificationId, operationId);
    }

    @DeleteMapping("/{specificationId}")
    public ResponseEntity<Void> deleteSpecification(@PathVariable("specificationId") String specificationId)
            throws IOException {
        specificationService.deleteSpecification(specificationId);
        return ResponseEntity.noContent().build();
    }
}
