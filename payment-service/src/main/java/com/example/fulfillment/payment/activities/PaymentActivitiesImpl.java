package com.example.fulfillment.payment.activities;

import com.example.fulfillment.common.activities.PaymentActivities;
import com.example.fulfillment.payment.entity.PaymentEntity;
import com.example.fulfillment.payment.repository.PaymentRepository;
import io.temporal.failure.ApplicationFailure;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.UUID;

// Synchronous payment provider integration: chargeCustomer blocks on the gateway's HTTP
// response and returns/throws before the activity method returns -- there is no webhook
// callback in the happy path (see OrderFulfillmentWorkflow.paymentEventReceived for the
// rare async dispute/chargeback case, which is out of band of the saga).
@Component
public class PaymentActivitiesImpl implements PaymentActivities {

    private final PaymentRepository paymentRepository;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${payment.gateway.url:}")
    private String gatewayUrl;

    public PaymentActivitiesImpl(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Override
    public String chargeCustomer(String orderId, String customerId, double amount, String paymentMethodToken) {
        String paymentId = UUID.randomUUID().toString();

        boolean approved;
        String declineReason = null;

        if (gatewayUrl != null && !gatewayUrl.isBlank()) {
            approved = callRealGateway(orderId, amount, paymentMethodToken);
        } else {
            // Local simulation so the project runs end to end without a real payment provider
            // wired up. Idempotency key = orderId, exactly as a real gateway integration
            // (Stripe idempotency-key header, etc) should be keyed, so a Temporal activity
            // retry after a network blip never double-charges.
            SimResult sim = simulateGatewayCall(orderId, amount, paymentMethodToken);
            approved = sim.approved();
            declineReason = sim.reason();
        }

        if (!approved) {
            paymentRepository.save(new PaymentEntity(paymentId, orderId, customerId, amount, "DECLINED"));
            // Non-retryable: a hard decline will not succeed on retry, fail straight into
            // the workflow's compensation path instead of burning retry attempts.
            throw ApplicationFailure.newNonRetryableFailure(
                "Payment declined: " + declineReason, "PaymentDeclined");
        }

        paymentRepository.save(new PaymentEntity(paymentId, orderId, customerId, amount, "CAPTURED"));
        return paymentId;
    }

    @Override
    public void refundPayment(String paymentId) {
        paymentRepository.findById(paymentId).ifPresent(payment -> {
            if ("CAPTURED".equals(payment.getStatus())) {
                if (gatewayUrl != null && !gatewayUrl.isBlank()) {
                    callRealRefund(paymentId);
                }
                payment.setStatus("REFUNDED");
                paymentRepository.save(payment);
            }
        });
    }

    private boolean callRealGateway(String orderId, double amount, String paymentMethodToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.add("Idempotency-Key", orderId); // gateway-side double-charge protection
        Map<String, Object> body = Map.of("amount", amount, "paymentMethodToken", paymentMethodToken);
        try {
            ResponseEntity<Map> response = restTemplate.exchange(
                gatewayUrl + "/charges", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (RestClientException e) {
            // Transient network/5xx errors surface as a normal exception -> Temporal's
            // RetryOptions on this activity will retry with backoff.
            throw new RuntimeException("Payment gateway call failed", e);
        }
    }

    private void callRealRefund(String paymentId) {
        try {
            restTemplate.postForEntity(gatewayUrl + "/refunds/" + paymentId, null, Map.class);
        } catch (RestClientException e) {
            throw new RuntimeException("Refund call failed", e);
        }
    }

    private SimResult simulateGatewayCall(String orderId, double amount, String paymentMethodToken) {
        if (paymentMethodToken == null || paymentMethodToken.isBlank()) {
            return new SimResult(false, "Missing payment method");
        }
        if (amount > 500_000) {
            return new SimResult(false, "Amount exceeds simulated card limit");
        }
        return new SimResult(true, null);
    }

    private record SimResult(boolean approved, String reason) {}
}
