package com.personalfinancehub.investment.sip.service;

import com.personalfinancehub.investment.sip.dto.SipPlanRequest;
import com.personalfinancehub.investment.sip.dto.SipPlanResponse;
import java.util.List;

public interface SipPlanService {

    List<SipPlanResponse> getPlans();

    SipPlanResponse createPlan(SipPlanRequest request);

    SipPlanResponse updatePlan(Long id, SipPlanRequest request);

    void deletePlan(Long id);
}
