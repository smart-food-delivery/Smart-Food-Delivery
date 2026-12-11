package com.smartfooddelivery.notification;

import com.smartfooddelivery.domain.OrderStatus;
import com.smartfooddelivery.model.Driver;
import com.smartfooddelivery.model.MenuItem;
import com.smartfooddelivery.model.Order;
import com.smartfooddelivery.model.OrderItem;
import com.smartfooddelivery.model.Restaurant;
import com.smartfooddelivery.model.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerNotificationObserverTest {

    private NotificationService notificationService;
    private CustomerNotificationObserver observer;
    private Order order;
    private User customer;

    @BeforeEach
    void setUp() {

        notificationService = mock(NotificationService.class);

        observer = new CustomerNotificationObserver(
                notificationService
        );

        customer = new User(
                1, "customer1", "hash", "Customer"
        );

        Restaurant restaurant = new Restaurant(
                1, "Pizza House", "Nablus", true
        );

        MenuItem pizza = new MenuItem(
                1, "Pizza", 25.0, 1
        );

        MenuItem juice = new MenuItem(
                2, "Juice", 5.0, 1
        );

        order = new Order(
                10,
                customer,
                restaurant,
                List.of(
                        new OrderItem(pizza, 2),
                        new OrderItem(juice, 3)
                ),
                "Nablus, Rafidia, Building 10"
        );

        order.setDeliveryDetails(10.0, 10.0);
    }

    private String getSentMessage() {

        ArgumentCaptor<String> captor =
                ArgumentCaptor.forClass(String.class);

        verify(notificationService).sendNotification(
                eq(customer),
                captor.capture()
        );

        verifyNoMoreInteractions(notificationService);

        return captor.getValue();
    }

    private void moveOrderToReady() {

        order.changeStatus(OrderStatus.CONFIRMED);
        order.changeStatus(OrderStatus.PREPARING);
        order.changeStatus(OrderStatus.READY);
    }

    @Test
    void notifiesCustomerWhenStatusChanges() {

        order.addObserver(observer);

        order.changeStatus(OrderStatus.CONFIRMED);

        String message = getSentMessage();

        assertTrue(message.contains("Order #10"));
        assertTrue(message.contains("PENDING to CONFIRMED"));
        assertTrue(message.contains("Hello customer1"));
        assertTrue(message.contains("Pizza House"));
        assertTrue(message.contains("Order Status: CONFIRMED"));
        assertTrue(message.contains(
                "Your order has been confirmed."
        ));
    }

    @Test
    void notifiesCustomerWhenDriverIsAssigned() {

        Driver driver = new Driver(
                1, "Ahmad", true, 2.5, 4.8
        );

        order.addObserver(observer);

        order.assignDriver(driver);

        String message = getSentMessage();

        assertTrue(message.contains("Driver Ahmad"));
        assertTrue(message.contains("Driver Name: Ahmad"));
        assertTrue(message.contains("Driver Rating: 4.8/5"));
        assertTrue(message.contains("Order ID: #10"));
    }

    @Test
    void notifiesCustomerWhenOrderIsOutForDelivery() {

        moveOrderToReady();

        order.addObserver(observer);

        order.changeStatus(OrderStatus.OUT_FOR_DELIVERY);

        String message = getSentMessage();

        assertTrue(message.contains("OUT FOR DELIVERY"));
        assertTrue(message.contains(
                "Estimated Arrival: 20 minutes."
        ));
    }

    @Test
    void notifiesCustomerWhenOrderIsDelivered() {

        moveOrderToReady();

        order.changeStatus(OrderStatus.OUT_FOR_DELIVERY);

        order.addObserver(observer);

        order.changeStatus(OrderStatus.DELIVERED);

        String message = getSentMessage();

        assertTrue(message.contains("DELIVERED"));

        assertTrue(message.contains(
                "Your order has been delivered successfully."
        ));

        assertFalse(message.contains("Estimated Arrival"));
    }

    @Test
    void includesOrderItemsAndQuantities() {

        order.addObserver(observer);

        order.changeStatus(OrderStatus.CONFIRMED);

        String message = getSentMessage();

        assertTrue(message.contains(
                "Pizza x 2 = 50.00 ILS"
        ));

        assertTrue(message.contains(
                "Juice x 3 = 15.00 ILS"
        ));
    }

    @Test
    void includesCorrectPaymentDetails() {

        order.addObserver(observer);

        order.changeStatus(OrderStatus.CONFIRMED);

        String message = getSentMessage();

        assertTrue(message.contains("Subtotal: 65.00 ILS"));
        assertTrue(message.contains("Delivery Fee: 10.00 ILS"));
        assertTrue(message.contains("Total: 75.00 ILS"));
        assertTrue(message.contains("Payment Status: UNPAID"));
        assertFalse(message.contains("Pricing Adjustment"));
    }

    @Test
    void includesDeliveryAddress() {

        order.addObserver(observer);

        order.changeStatus(OrderStatus.CONFIRMED);

        String message = getSentMessage();

        assertTrue(message.contains(
                "Nablus, Rafidia, Building 10"
        ));
    }

    @Test
    void handlesOrderWithoutAssignedDriver() {

        order.addObserver(observer);

        order.changeStatus(OrderStatus.CONFIRMED);

        String message = getSentMessage();

        assertTrue(message.contains(
                "Driver: Not assigned yet"
        ));
    }

    @Test
    void notifiesCustomerWhenOrderIsCancelled() {

        order.addObserver(observer);

        order.cancel();

        String message = getSentMessage();

        assertTrue(message.contains("CANCELLED"));

        assertTrue(message.contains(
                "Your order has been cancelled."
        ));

        assertFalse(message.contains("Estimated Arrival"));
    }

    @Test
    void notifiesCustomerWhenOrderIsPreparing() {

        order.changeStatus(OrderStatus.CONFIRMED);

        order.addObserver(observer);

        order.changeStatus(OrderStatus.PREPARING);

        String message = getSentMessage();

        assertTrue(message.contains(
                "Your food is being prepared."
        ));
    }

    @Test
    void notifiesCustomerWhenOrderIsReady() {

        order.changeStatus(OrderStatus.CONFIRMED);
        order.changeStatus(OrderStatus.PREPARING);

        order.addObserver(observer);

        order.changeStatus(OrderStatus.READY);

        String message = getSentMessage();

        assertTrue(message.contains(
                "Your order is ready for delivery."
        ));
    }

    @Test
    void roundsEstimatedArrivalUp() {

        order.setDeliveryDetails(2.2, 5.0);

        moveOrderToReady();

        order.addObserver(observer);

        order.changeStatus(OrderStatus.OUT_FOR_DELIVERY);

        String message = getSentMessage();

        assertTrue(message.contains(
                "Estimated Arrival: 5 minutes."
        ));
    }

    @Test
    void rejectsMissingNotificationService() {

        assertThrows(
                NullPointerException.class,
                () -> new CustomerNotificationObserver(null)
        );
    }
}