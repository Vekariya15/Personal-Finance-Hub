package com.personalfinancehub.investment.sip.controller;

import com.personalfinancehub.investment.sip.dto.SipPlanRequest;
import com.personalfinancehub.investment.sip.dto.SipPlanResponse;
import com.personalfinancehub.investment.sip.service.SipPlanService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/investments/sip-plans")
public class SipPlanController {

    private final SipPlanService service;

    public SipPlanController(SipPlanService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<SipPlanResponse>> getPlans() {
        return ResponseEntity.ok(service.getPlans());
    }

    @PostMapping
    public ResponseEntity<SipPlanResponse> createPlan(
            @Valid @RequestBody SipPlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createPlan(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SipPlanResponse> updatePlan(
            @PathVariable Long id,
            @Valid @RequestBody SipPlanRequest request) {
        return ResponseEntity.ok(service.updatePlan(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePlan(@PathVariable Long id) {
        service.deletePlan(id);
        return ResponseEntity.noContent().build();
    }
}
