package com.example.fulfillment.inventory.config;

import com.example.fulfillment.inventory.activities.InventoryActivitiesImpl;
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
    public WorkerFactory workerFactory(WorkflowClient client, InventoryActivitiesImpl inventoryActivities) {
        WorkerFactory factory = WorkerFactory.newInstance(client);
        // Same task queue as order-service -- this worker only registers the activities
        // it owns, so Temporal routes inventory activity tasks here specifically.
        Worker worker = factory.newWorker(TASK_QUEUE);
        worker.registerActivitiesImplementations(inventoryActivities);
        factory.start();
        return factory;
    }
}
