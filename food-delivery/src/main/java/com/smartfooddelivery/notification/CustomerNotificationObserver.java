package com.smartfooddelivery.notification;

import com.smartfooddelivery.domain.OrderStatus;
import com.smartfooddelivery.model.Driver;
import com.smartfooddelivery.model.Order;
import com.smartfooddelivery.model.OrderItem;

import java.util.Locale;
import java.util.Objects;

public class CustomerNotificationObserver implements OrderObserver {

    private static final double AVERAGE_SPEED_KMH = 30.0;

    private final NotificationService notificationService;

    public static CustomerNotificationObserver fromEnvironment() {
        return new CustomerNotificationObserver(
                EmailNotificationService.fromEnvironment()
        );
    }

    public CustomerNotificationObserver(
            NotificationService notificationService) {

        this.notificationService = Objects.requireNonNull(
                notificationService,
                "Notification service is required"
        );
    }

    @Override
    public void onStatusChanged(
            Order order,
            OrderStatus oldStatus,
            OrderStatus newStatus) {

        String message = "Order #" + order.getId()
                + " status changed from " + oldStatus
                + " to " + newStatus + ".\n\n"
                + buildOrderDetails(order, order.getAssignedDriver());

        sendToCustomer(order, message);
    }

    @Override
    public void onDriverAssigned(Order order, Driver driver) {

        String message = "Driver " + driver.getName()
                + " has been assigned to your order #"
                + order.getId() + ".\n\n"
                + buildOrderDetails(order, driver);

        sendToCustomer(order, message);
    }

    private String buildOrderDetails(Order order, Driver driver) {

        StringBuilder details = new StringBuilder();

        details.append("Hello ")
                .append(order.getCustomer().getUsername())
                .append(",\n\n");

        details.append("========== ORDER DETAILS ==========\n");

        details.append("Order ID: #")
                .append(order.getId())
                .append("\n");

        details.append("Restaurant: ")
                .append(order.getRestaurant().getName())
                .append("\n");

        details.append("Order Status: ")
                .append(order.getStatus().name().replace('_', ' '))
                .append("\n\n");

        appendOrderItems(details, order);
        appendPaymentDetails(details, order);
        appendDeliveryDetails(details, order, driver);

        details.append("\nThank you for choosing ")
                .append("Smart Food Delivery!");

        return details.toString();
    }

    private void appendOrderItems(
            StringBuilder details, Order order) {

        details.append("========== ORDER ITEMS ==========\n");

        for (OrderItem item : order.getItems()) {

            details.append("- ")
                    .append(item.getMenuItem().getName())
                    .append(" x ")
                    .append(item.getQuantity())
                    .append(" = ")
                    .append(formatPrice(item.getSubtotal()))
                    .append("\n");
        }

        details.append("\n");
    }

    private void appendPaymentDetails(
            StringBuilder details, Order order) {

        details.append("========== PAYMENT DETAILS ==========\n");

        details.append("Subtotal: ")
                .append(formatPrice(order.getSubtotal()))
                .append("\n");

        details.append("Delivery Fee: ")
                .append(formatPrice(order.getDeliveryFee()))
                .append("\n");

        double adjustment = order.getTotal()
                - order.getSubtotal()
                - order.getDeliveryFee();

        if (Math.abs(adjustment) >= 0.005) {
            details.append("Pricing Adjustment: ")
                    .append(formatPrice(adjustment))
                    .append("\n");
        }

        details.append("Total: ")
                .append(formatPrice(order.getTotal()))
                .append("\n");

        details.append("Payment Status: ")
                .append(order.getPaymentStatus())
                .append("\n\n");
    }

    private void appendDeliveryDetails(
            StringBuilder details,
            Order order,
            Driver driver) {

        details.append("========== DELIVERY DETAILS ==========\n");

        details.append("Delivery Address: ")
                .append(order.getDeliveryAddress())
                .append("\n");

        if (driver != null) {

            details.append("Driver Name: ")
                    .append(driver.getName())
                    .append("\n");

            details.append("Driver Rating: ")
                    .append(driver.getRating())
                    .append("/5\n");

        } else {

            details.append("Driver: Not assigned yet\n");
        }

        details.append(getDeliveryMessage(order))
                .append("\n");
    }

    private String getDeliveryMessage(Order order) {

        return switch (order.getStatus()) {

            case PENDING ->
                    "Your order is waiting for confirmation.";

            case CONFIRMED ->
                    "Your order has been confirmed.";

            case PREPARING ->
                    "Your food is being prepared.";

            case READY ->
                    "Your order is ready for delivery.";

            case OUT_FOR_DELIVERY ->
                    "Estimated Arrival: "
                            + calculateEstimatedMinutes(order)
                            + " minutes.";

            case DELIVERED ->
                    "Your order has been delivered successfully.";

            case CANCELLED ->
                    "Your order has been cancelled.";
        };
    }

    private long calculateEstimatedMinutes(Order order) {

        double distance = order.getDeliveryDistanceKm();

        return (long) Math.ceil(
                (distance / AVERAGE_SPEED_KMH) * 60
        );
    }

    private String formatPrice(double amount) {

        return String.format(Locale.ROOT, "%.2f ILS", amount);
    }

    private void sendToCustomer(Order order, String message) {

        notificationService.sendNotification(
                order.getCustomer(),
                message
        );
    }
}