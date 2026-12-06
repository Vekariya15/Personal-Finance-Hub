package com.personalfinancehub.investment.sip.repository;

import com.personalfinancehub.investment.sip.entity.SipPlan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SipPlanRepository extends JpaRepository<SipPlan, Long> {

    List<SipPlan> findAllByOrderByStatusAscSchemeNameAsc();
}
