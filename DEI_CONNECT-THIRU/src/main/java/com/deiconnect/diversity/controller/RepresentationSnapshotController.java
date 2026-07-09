package com.deiconnect.diversity.controller;

import com.deiconnect.diversity.dto.GenerateSnapshotRequest;
import com.deiconnect.diversity.dto.GenerateSnapshotResult;
import com.deiconnect.diversity.dto.RepresentationSnapshotResponse;
import com.deiconnect.diversity.enums.DemographicDimension;
import com.deiconnect.diversity.enums.SnapshotStatus;
import com.deiconnect.diversity.service.RepresentationSnapshotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/representation-snapshots")
@RequiredArgsConstructor
public class RepresentationSnapshotController {

    private final RepresentationSnapshotService service;

    @PostMapping("/generate")
    @PreAuthorize("hasRole('DEI_MANAGER')")
    public ResponseEntity<GenerateSnapshotResult> generate(
            @Valid @RequestBody GenerateSnapshotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.generate(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DEI_MANAGER','EXECUTIVE')")
    public ResponseEntity<Page<RepresentationSnapshotResponse>> search(
            @RequestParam(required = false) DemographicDimension dimension,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long gradeId,
            @RequestParam(required = false) SnapshotStatus status,
            @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(service.search(dimension, departmentId, gradeId, status, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEI_MANAGER','EXECUTIVE')")
    public ResponseEntity<RepresentationSnapshotResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @PutMapping("/{id}/publish")
    @PreAuthorize("hasRole('DEI_MANAGER')")
    public ResponseEntity<RepresentationSnapshotResponse> publish(@PathVariable Long id) {
        return ResponseEntity.ok(service.publish(id));
    }
}
