# Smart Food Delivery Management System

A Java and Maven project for managing restaurant menus, food orders, pricing,
cash payments, driver assignment, and customer email notifications.

## Build, tests, and coverage

Use Java 17 or later and Maven. From the repository root, run:

```powershell
mvn -f food-delivery/pom.xml clean verify
```

In IntelliJ IDEA, you can also open the Maven tool window and run `clean`
followed by `verify` under `food-delivery → Lifecycle`.

The build runs the automated tests and generates a JaCoCo report. To open
the report from the repository root on Windows, run:

```powershell
Start-Process .\food-delivery\target\site\jacoco\index.html
```

Automated notification tests use mocks. The manual demos described below
send real emails and run separately from the automated test suite.

### GitHub Actions and SonarQube Cloud

The workflow in `.github/workflows/build.yml` runs Maven from the
`food-delivery` directory on pushes to `main` and on pull requests
targeting `main`. It runs `clean verify`, generates the JaCoCo report,
and submits the analysis to SonarQube Cloud using the `SONAR_TOKEN`
GitHub Actions secret.

- [GitHub Actions runs](https://github.com/smart-food-delivery/Smart-Food-Delivery/actions)
- [SonarQube Cloud coverage, issues, and quality gate](https://sonarcloud.io/dashboard?id=smart-food-delivery_Smart-Food-Delivery)

## Customer email notifications

Customers receive an email when an order changes status or a driver is
assigned. Each message includes the order number, restaurant, items and
quantities, subtotal, delivery fee, final total, payment status, and
delivery address. Once a driver is assigned, the message also includes
the driver's name and rating.

When the order goes out for delivery, the email includes an estimated
travel time based on the delivery distance and an assumed average speed
of 30 km/h. The estimate is calculated at dispatch.

### Configure SMTP

1. In `food-delivery`, copy `.env.example` to `.env` and fill in the
   settings supplied by your SMTP provider. Keep credentials out of Git.
   Environment variables take precedence over values in `.env`.
2. Set `SMTP_SECURITY` to `starttls` for STARTTLS, usually on port 587,
   or `ssl` for implicit TLS, usually on port 465.
3. For a customer loaded from `src/main/resources/users.txt`, add the
   email address as the optional fifth column:

   ```text
   id,username,passwordHash,role,email
   ```

   Existing four-column records still load. Sending an email requires
   an address for the recipient. Programmatic callers can supply it
   with `new User(id, username, passwordHash, role, email)`.

4. Supply the customer notification observer when constructing `OrderService`:

   ```java
   OrderService orders = new OrderService(
           orderRepository,
           restaurantRepository,
           deliveryPolicy,
           CustomerNotificationObserver.fromEnvironment()
   );
   ```

### Send one test email

`EmailSmokeDemo` is a manual console program under `src/test/java`.
From the `food-delivery` directory on Windows, run the following commands.
Replace `your-address@example.com` with an address you can check.

```powershell
mvn test-compile dependency:copy-dependencies
java -cp "target/test-classes;target/classes;target/dependency/*" com.smartfooddelivery.notification.EmailSmokeDemo your-address@example.com
```

### Run the complete order notification demo

1. Configure SMTP as described above.
2. In IntelliJ IDEA, open
   `food-delivery/src/test/java/com/smartfooddelivery/notification/OrderNotificationDemo.java`.
   Run its `main` method with `food-delivery` as the working directory,
   or supply the SMTP settings through the run configuration.
3. Enter an email address you can check.
4. Type `YES` at the first prompt to confirm order #10 and send the
   confirmation email.
5. Type `YES` at the second prompt to send the remaining five emails.

A complete run sends six notifications:


| Event | What the customer receives |

|---|---|
| Order confirmed | Order details, prices, and delivery address |
| Driver assigned | The assigned driver's name and rating |
| Preparing | Confirmation that the restaurant is preparing the food |
| Ready | Confirmation that the order is ready for delivery |
| Out for delivery | Driver details and estimated travel time |
| Delivered | Delivery confirmation and the final payment status |

The demo order contains two pizzas with a subtotal of **50.00 ILS**.
Delivery costs **10.00 ILS**, bringing the total to **60.00 ILS**.
For the 5 km trip, the dispatch email shows an estimated travel time of
**10 minutes**. The demo then records the cash payment before marking
the order as delivered, so the final email shows **Payment Status: PAID**.

To find the messages, search your inbox and spam folder for
`Smart Food Delivery - Order update`.

### Driver assignment and notification failure

Email delivery is synchronous, with 10-second connection, read, and write
timeouts. Successful sending means the SMTP server accepted the message.

The order records the assigned driver and marks the driver unavailable
before notifying observers. If sending fails, the caller receives an
exception, the assignment stays in place, and the driver remains busy.
Check the order state before retrying an action. The project currently
has no automatic retry or delivery queue.

## Pricing strategies — US4.3

| Strategy | Calculation |

|---|---|
| Normal | Food subtotal plus delivery fee |
| Promotional | Apply a configurable percentage discount to the food subtotal, then add the full delivery fee |
| Peak-hour | Apply a configurable percentage surcharge to the delivery fee, then add the food subtotal |

Orders use normal pricing by default. The caller explicitly selects a
promotional or peak-hour strategy and supplies the percentage. Final
totals are rounded to two decimal places using `HALF_UP`.

The pricing strategy and delivery details can be changed while the order
is `PENDING` and `UNPAID`.

For example, to apply a 10% promotional discount before confirmation:

```text
order.setPricingStrategy(new PromotionalPricingStrategy(10.0));
double total = order.getTotal();
```

## Cash payments — US4.4

`OrderPaymentService` processes cash payments using the final order total,
including delivery and pricing adjustments. Cash is collected while the
order is `OUT_FOR_DELIVERY`, before it is marked `DELIVERED`.

- New orders start with payment status `UNPAID`.
- Successful payment changes the payment status to `PAID` and returns
  the customer's change.
- Insufficient or invalid cash is rejected and leaves the order `UNPAID`.
- A second payment on an already paid order is rejected.
- Amounts must be finite, non-negative, and represent whole cents.
- A zero-value bill is supported.

Payment and delivery status are updated separately. Recording a payment
does not automatically mark the order as delivered.

```java
OrderPaymentService payments = new OrderPaymentService(
        orderRepository,
        new CashPaymentService()
);

double change = payments.payOrder(orderId, amountReceived);
```

Automated tests cover successful and failed payments using a mocked
`PaymentService`, as well as integration with the real `CashPaymentService`.

## Order types — US5.1 and US5.2

| Type | Rule |

|---|---|
| `StandardOrder` | Uses the standard pricing and delivery policies |
| `ExpressOrder` | Adds a positive fixed fee after the pricing strategy calculates the total. The express fee stays fixed under promotional and peak-hour pricing. |
| `ScheduledOrder` | Requires a delivery time strictly in the future at creation. An injected `Clock` makes validation testable. |

`OrderService` supports creating all three types. It validates restaurant
and item availability, checks that each item belongs to the selected
restaurant, and applies the minimum subtotal, delivery zone, and address
rules. Scheduled orders store the requested delivery time. Automatic
dispatch at that time is outside the current implementation.

Tests cover type-specific rules, totals, order creation through the service,
and rejection of invalid orders before saving. Tests use a mocked `Clock`
for time-dependent cases.

## Project scope and libraries

The project provides service classes and two manual console entry points,
`EmailSmokeDemo` and `OrderNotificationDemo`. A complete customer-facing
application is outside the current implementation.

Email delivery uses [Eclipse Angus Mail](https://eclipse-ee4j.github.io/angus-mail/).
Local environment configuration uses [dotenv-java](https://github.com/cdimascio/dotenv-java).