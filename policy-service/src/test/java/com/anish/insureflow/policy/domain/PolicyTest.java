package com.anish.insureflow.policy.domain;

import static com.anish.insureflow.policy.domain.PolicyStatus.ISSUED;
import static com.anish.insureflow.policy.domain.PolicyStatus.QUOTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PolicyTest {

    @Test
    void startsAsAQuoteWithoutAPolicyNumber() {
        // given / when: create a quote
        Policy createdQuote = quote();
        assertThat(createdQuote.getStatus()).isEqualTo(QUOTED);
        assertThat(createdQuote.getPolicyNumber()).isNull();
        // then: the status is QUOTED, and the policy number is null
    }

    @Test
    void issuingSetsTheStatusAndTheNumber() {
        // given: a quote
        Policy policy = quote();

        // when: issue it as "POL-1"
        policy.issue("POL-1");

        // then: the status is ISSUED, and the number is "POL-1"
        assertThat(policy.getStatus()).isEqualTo(ISSUED);
        assertThat(policy.getPolicyNumber()).isEqualTo("POL-1");
    }

    @Test
    void cannotBeIssuedTwice() {
        // given: a policy already issued as "POL-1"
        Policy policy = quote();
        policy.issue("POL-1");

        // when / then: issuing it as "POL-2" throws IllegalStateException
        assertThatThrownBy(() -> policy.issue("POL-2"))
                .isInstanceOf(IllegalStateException.class);

        // then: it is still issued, and the number is still "POL-1"
        assertThat(policy.getStatus()).isEqualTo(ISSUED);
        assertThat(policy.getPolicyNumber()).isEqualTo("POL-1");
    }

    @Test
    void refusesANegativePremium() {
        // when / then: creating a policy with a premium of -500 throws IllegalArgumentException
        assertThatThrownBy(() -> quoteWithPremium("-500.00"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** A valid quote to start from. */
    private static Policy quote() {
        return quoteWithPremium("10000.00");
    }

    private static Policy quoteWithPremium(String premium) {
        return new Policy("CUS-1", "MOTOR_COMP", new BigDecimal(premium), "INR", PaymentFrequency.MONTHLY,
                LocalDate.of(2027, 1, 1), LocalDate.of(2028, 1, 1));
    }
}
