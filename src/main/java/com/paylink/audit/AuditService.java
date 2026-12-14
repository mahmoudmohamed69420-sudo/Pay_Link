package com.paylink.audit;

import org.springframework.stereotype.Service;

@Service
public class AuditService {
    public void record(String action, String actor) {
        System.out.println("[AUDIT] Action: " + action + " by " + actor);
    }
}
