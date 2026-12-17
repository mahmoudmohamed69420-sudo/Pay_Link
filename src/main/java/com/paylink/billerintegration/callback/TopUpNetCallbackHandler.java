package com.paylink.billerintegration.callback;

/** Decoupled listener interface for downstream payment orchestration. */
public interface TopUpNetCallbackHandler {

  void handle(TopUpNetCallbackEvent event);
}
