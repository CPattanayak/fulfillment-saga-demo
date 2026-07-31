package com.example.fulfillment.order.config;

import com.example.fulfillment.order.activities.OrderActivitiesImpl;
import com.example.fulfillment.order.workflow.OrderFulfillmentWorkflowImpl;
import io.temporal.client.WorkflowClient;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TemporalConfig {

    public static final String TASK_QUEUE = "order-fulfillment-task-queue";

    @Value("${temporal.serviceAddress:127.0.0.1:7233}")
    private String serviceAddress;

    @Bean
    public WorkflowServiceStubs workflowServiceStubs() {
        return WorkflowServiceStubs.newServiceStubs(
            WorkflowServiceStubsOptions.newBuilder().setTarget(serviceAddress).build());
    }

    @Bean
    public WorkflowClient workflowClient(WorkflowServiceStubs serviceStubs) {
        return WorkflowClient.newInstance(serviceStubs);
    }

    @Bean
    public WorkerFactory workerFactory(WorkflowClient client, OrderActivitiesImpl orderActivities) {
        WorkerFactory factory = WorkerFactory.newInstance(client);
        Worker worker = factory.newWorker(TASK_QUEUE);
        worker.registerWorkflowImplementationTypes(OrderFulfillmentWorkflowImpl.class);
        // Inventory/Payment/Shipment/Notification activities run in their OWN service processes,
        // polling the SAME task queue name from their own worker (see each service's TemporalConfig).
        // This service only needs to register the activities it owns locally.
        worker.registerActivitiesImplementations(orderActivities);
        factory.start();
        return factory;
    }
}
