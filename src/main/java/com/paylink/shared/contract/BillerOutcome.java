package com.paylink.shared.contract;

/**
 * Every biller protocol (JSON, SOAP faults, async replies, timeouts) is mapped to one of these four
 * results by its adapter. The payment module only ever sees this type.
 */
public sealed interface BillerOutcome {

    /** Biller confirmed the payment: SentToBiller to Completed. */
    record Confirmed(String externalRef) implements BillerOutcome {}

    /** Biller refused: SentToBiller to Failed. */
    record Refused(String reasonCode, String message) implements BillerOutcome {}

    /** Async biller (TopUpNet) accepted; the final answer arrives by callback. */
    record Accepted(String externalRef) implements BillerOutcome {}

    /** No answer within the timeout: SentToBiller to Unknown. Money stays held. */
    record TimedOut() implements BillerOutcome {}
}
