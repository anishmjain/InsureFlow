package com.anish.insureflow.policy.domain;

public enum PaymentFrequency {
    MONTHLY,
    QUARTERLY,
    ANNUAL

    // Decision for you: should each value carry its instalment count —
    // MONTHLY(12), QUARTERLY(4), ANNUAL(1) — with a private int field?
    // Phase 3 splits the premium by exactly this number. Putting it here
    // means billing never writes a switch statement over the enum.

}

