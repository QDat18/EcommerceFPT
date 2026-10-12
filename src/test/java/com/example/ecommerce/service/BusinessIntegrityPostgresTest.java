package com.example.ecommerce.service;

import com.example.ecommerce.config.VNPayConfig;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;
import java.util.Map;
import java.util.TreeMap;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({VoucherService.class, EmailOutboxStore.class, VNPayService.class, VNPayConfig.class,
        ReportRepository.class, ReportService.class, com.example.ecommerce.service.impl.OrderServiceImpl.class,
        OrderNotificationService.class, com.example.ecommerce.service.render.OrderNotificationContent.class, OrderItemService.class, OrderStateTransitionService.class, OrderCancellationStateService.class,
        CheckoutService.class, PaymentService.class, PaymentSignatureService.class, PaidEmailOutboxService.class,
        ReportDefinitionRepository.class, ReportParamValidator.class, JasperReportService.class, DashboardRepository.class})
@ImportAutoConfiguration({JdbcTemplateAutoConfiguration.class, org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration.class, org.springframework.boot.autoconfigure.thymeleaf.ThymeleafAutoConfiguration.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@EnabledIfEnvironmentVariable(named = "BUSINESS_TEST_DB_URL", matches = ".+")
@org.springframework.test.context.ActiveProfiles("demo")
class BusinessIntegrityPostgresTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry props) {
        props.add("spring.datasource.url", () -> System.getenv("BUSINESS_TEST_DB_URL"));
        props.add("spring.datasource.username", () -> "postgres");
        props.add("spring.datasource.password", () -> "review-test-only");
        props.add("vnpay.tmnCode", () -> "TESTSHOP");
        props.add("vnpay.hashSecret", () -> "test-only-signing-key");
        props.add("app.notification.email-enabled", () -> "true");
        props.add("app.notification.legacy-order-emails", () -> "true");
        props.add("app.notification.backoff-base", () -> "1m");
        props.add("app.payment.hmac-secret", () -> "test-payment-signing-secret");
    }

    @Autowired private VoucherService vouchers;
    @Autowired private VoucherRepository voucherRepo;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EmailOutboxStore outbox;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private VNPayService payments;
    @Autowired private VNPayConfig config;
    @Autowired private OrderRepository orders;
    @Autowired private CustomerRepository customers;
    @Autowired private VNPayPaymentAttemptRepository attempts;
    @Autowired private ReportService reports;
    @Autowired private OrderService orderService;
    @Autowired private ProductRepository products;
    @Autowired private UserRepository users;
    @Autowired private OrderItemService itemService;
    @Autowired private CheckoutService checkout;
    @Autowired private PaymentService paymentService;
    @Autowired private PaymentSignatureService paymentSignatures;
    @Autowired private PaymentRepository paymentRepo;
    @Autowired private OrderStatusHistoryRepository stateHistory;
    @Autowired private JasperReportService jasper;
    @Autowired private DashboardRepository dashboardData;
    @Autowired private ReportDefinitionRepository definitions;
    @Autowired private ReportParamValidator paramValidator;
    @Autowired private PaidEmailOutboxService paidOutbox;
    @MockitoBean private OrderMapper mapper;
    @MockitoBean private PurchaseTicketService tickets;

    @BeforeEach
    void cleanTestDatabase() {
        jdbc.execute("TRUNCATE vnpay_payment_attempt, orders, customer, product, users, voucher, email_outbox RESTART IDENTITY CASCADE");
    }

    @Test
    void concurrentReservationsCannotExceedLastVoucherUse() throws Exception {
        voucherRepo.saveAndFlush(Voucher.builder().code("LASTONE").maxUsage(1).build());
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> reserve = () -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                try { vouchers.reserveVoucher("LASTONE", BigDecimal.TEN); return true; }
                catch (DataConstraintException unavailable) { return false; }
            };
            Future<Boolean> a = workers.submit(reserve), b = workers.submit(reserve);
            start.countDown();
            assertNotEquals(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS));
        }
        assertEquals(1, voucherRepo.findByCodeIgnoreCase("LASTONE").orElseThrow().getCurrentUsage());
    }

    @Test
    void orderTransactionRollbackReturnsReservedVoucherUse() {
        voucherRepo.saveAndFlush(Voucher.builder().code("ROLLBACK").maxUsage(1).build());
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactionManager).execute(status -> {
            vouchers.reserveVoucher("ROLLBACK", BigDecimal.TEN);
            throw new IllegalStateException("Order failed after reserving voucher");
        }));
        assertEquals(0, voucherRepo.findByCodeIgnoreCase("ROLLBACK").orElseThrow().getCurrentUsage());
    }

    @Test
    void emailRetriesFourTimesAndStopsAfterFifthFailure() {
        outbox.queueTestEmail("test@example.com");
        for (int attempt = 1; attempt <= 5; attempt++) {
            var batch = outbox.claimDue();
            assertEquals(1, batch.size());
            assertEquals(attempt, batch.getFirst().attempts());
            LocalDateTime before = LocalDateTime.now();
            outbox.markFailed(batch.getFirst(), new IllegalStateException("SMTP unavailable"));
            assertEquals(attempt == 5 ? "FAILED" : "PENDING", jdbc.queryForObject("SELECT status FROM email_outbox", String.class));
            LocalDateTime retryAt = jdbc.queryForObject("SELECT next_attempt_at FROM email_outbox", Timestamp.class).toLocalDateTime();
            // PostgreSQL TIMESTAMP stores microseconds; allow rounding of Java nanoseconds.
            long backoffMinutes = 1L << (attempt - 1);
            assertFalse(retryAt.isBefore(before.plusMinutes(backoffMinutes).minusNanos(1_000_000)));
            assertFalse(retryAt.isAfter(LocalDateTime.now().plusMinutes(backoffMinutes).plusNanos(1_000_000)));
            jdbc.update("UPDATE email_outbox SET next_attempt_at=now()-interval '1 minute'");
        }
        assertTrue(outbox.claimDue().isEmpty());
        assertEquals(5, jdbc.queryForObject("SELECT attempts FROM email_outbox", Integer.class));
    }

    @Test
    void expiredLeaseAtAttemptFiveCannotGenerateSixthSend() {
        outbox.queueTestEmail("test@example.com");
        jdbc.update("UPDATE email_outbox SET status='PROCESSING', attempts=5, claim_until=now()-interval '1 minute'");
        assertTrue(outbox.claimDue().isEmpty());
        assertEquals("FAILED", jdbc.queryForObject("SELECT status FROM email_outbox", String.class));
        assertEquals(5, jdbc.queryForObject("SELECT attempts FROM email_outbox", Integer.class));
    }

    @Test
    void concurrentClaimersNeverClaimSameEmail() throws Exception {
        outbox.queueTestEmail("test@example.com");
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> outbox.claimDue());
            var b = workers.submit(() -> outbox.claimDue());
            assertEquals(1, a.get(10, TimeUnit.SECONDS).size() + b.get(10, TimeUnit.SECONDS).size());
        }
    }

    @Test
    void concurrentCallbacksForSameAttemptOnlyMarkOrderPaidOnce() throws Exception {
        Customer customer = customers.saveAndFlush(Customer.builder().name("Test").email("test@example.com").build());
        Order order = orders.saveAndFlush(Order.builder().customer(customer).totalAmount(BigDecimal.TEN).status(OrderStatus.AWAITING_PAYMENT).build());
        attempts.saveAndFlush(VNPayPaymentAttempt.builder().order(order).txnRef("reference").amountMinor(1000)
                .merchantCode("TESTSHOP").createdAt(java.time.Instant.now()).expiresAt(java.time.Instant.now().plusSeconds(900)).build());
        Map<String, String> params = new TreeMap<>(Map.of("vnp_TxnRef", "reference", "vnp_Amount", "1000", "vnp_TmnCode", "TESTSHOP",
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "00", "vnp_TransactionNo", "98765"));
        String payload = params.entrySet().stream().map(e -> e.getKey()+"="+URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII)).collect(Collectors.joining("&"));
        params.put("vnp_SecureHash", config.hmacSHA512(config.vnp_HashSecret, payload));
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            var a = workers.submit(() -> payments.handleVNPayReturn(Map.copyOf(params)));
            var b = workers.submit(() -> payments.handleVNPayReturn(Map.copyOf(params)));
            a.get(10, TimeUnit.SECONDS); b.get(10, TimeUnit.SECONDS);
        }
        Order paid = orders.findById(order.getId()).orElseThrow();
        assertNotNull(paid.getPaidAt());
        assertEquals(1L, paid.getVersion());
        assertEquals("98765", paid.getPaymentReference());
        assertEquals("SUCCESS", attempts.findByTxnRef("reference").orElseThrow().getStatus());
    }

    @Test
    void dashboardKeepsCompletedRevenueAllOrderCountAndSevenDayWindow() {
        Customer customer = customers.saveAndFlush(Customer.builder().name("Report").email("report@example.com").build());
        orders.saveAndFlush(Order.builder().customer(customer).totalAmount(new BigDecimal("12.34"))
                .status(OrderStatus.COMPLETED).build());
        Order old = orders.saveAndFlush(Order.builder().customer(customer).totalAmount(new BigDecimal("20.00"))
                .status(OrderStatus.COMPLETED).build());
        jdbc.update("UPDATE orders SET created_at=now()-interval '8 days' WHERE id=?", old.getId());
        orders.saveAndFlush(Order.builder().customer(customer).totalAmount(new BigDecimal("99.00"))
                .status(OrderStatus.PENDING).build());
        var result = reports.getDashboardReport();
        assertEquals(0, new BigDecimal("32.34").compareTo(result.getTotalRevenue()));
        assertEquals(3L, result.getTotalOrders());
        assertEquals(1L, result.getPendingOrders());
        assertEquals(1, result.getDailyRevenue().size());
        assertEquals(0, new BigDecimal("12.34").compareTo(result.getDailyRevenue().getFirst().getRevenue()));
    }

    private com.example.ecommerce.dto.request.order.CreateOrderRequest orderRequest(String voucherCode) {
        Customer customer = customers.findAll().stream().filter(c->"buyer@example.com".equals(c.getEmail())).findFirst()
                .orElseGet(()->customers.saveAndFlush(Customer.builder().name("Buyer").email("buyer@example.com").build()));
        Product product = products.saveAndFlush(Product.builder().name("Product").stock(5).price(new BigDecimal("123.45")).build());
        return com.example.ecommerce.dto.request.order.CreateOrderRequest.builder().customerId(customer.getId())
                .voucherCode(voucherCode).items(List.of(
                        com.example.ecommerce.dto.request.order.OrderItemRequest.builder().productId(product.getId()).quantity(1).build(),
                        com.example.ecommerce.dto.request.order.OrderItemRequest.builder().productId(product.getId()).quantity(2).build()))
                .build();
    }

    @Test
    void createOrderKeepsDuplicateLinesPercentageMathStockHistoryAndOutbox() {
        voucherRepo.saveAndFlush(Voucher.builder().code("TENPERCENT").discountPercentage(BigDecimal.TEN).build());
        var request = orderRequest("TENPERCENT");
        orderService.createOrder(request, null);
        var capture = org.mockito.ArgumentCaptor.forClass(Order.class);
        org.mockito.Mockito.verify(mapper).toResponse(capture.capture());
        Order order = capture.getValue();
        assertEquals(0, new BigDecimal("333.315").compareTo(order.getTotalAmount()));
        assertEquals(0, new BigDecimal("37.035").compareTo(order.getDiscountAmount()));
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(1, order.getItems().size());
        assertEquals(2, products.findById(request.getItems().getFirst().getProductId()).orElseThrow().getStock());
        assertEquals(1, voucherRepo.findByCodeIgnoreCase("TENPERCENT").orElseThrow().getCurrentUsage());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM order_approval_history", Integer.class));
        assertEquals("PENDING", jdbc.queryForObject("SELECT status FROM email_outbox", String.class));
        assertEquals("Đã đặt hàng thành công #" + order.getId(), jdbc.queryForObject("SELECT subject FROM email_outbox", String.class));
    }

    @Test
    void createOrderStillClampsTotalAtZeroWithoutClampingFixedDiscount() {
        voucherRepo.saveAndFlush(Voucher.builder().code("LARGE").discountAmount(new BigDecimal("1000")).build());
        orderService.createOrder(orderRequest("LARGE"), null);
        var capture = org.mockito.ArgumentCaptor.forClass(Order.class);
        org.mockito.Mockito.verify(mapper).toResponse(capture.capture());
        assertEquals(0, BigDecimal.ZERO.compareTo(capture.getValue().getTotalAmount()));
        assertEquals(0, new BigDecimal("1000").compareTo(capture.getValue().getDiscountAmount()));
    }

    @Test
    void ticketFailureRollsBackOrderStockAndVoucherTogether() {
        voucherRepo.saveAndFlush(Voucher.builder().code("ROLLBACKORDER").discountAmount(BigDecimal.ONE).build());
        var request = orderRequest("ROLLBACKORDER");
        org.mockito.Mockito.doThrow(new IllegalStateException("Ticket failed"))
                .when(tickets).createTicketsForOrder(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.isNull(),
                        org.mockito.ArgumentMatchers.anyString());
        assertThrows(IllegalStateException.class, () -> orderService.createOrder(request, null));
        assertEquals(0, orders.count());
        assertEquals(5, products.findById(request.getItems().getFirst().getProductId()).orElseThrow().getStock());
        assertEquals(0, voucherRepo.findByCodeIgnoreCase("ROLLBACKORDER").orElseThrow().getCurrentUsage());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM email_outbox", Integer.class));
    }

    @Test
    void responseFailureAlsoRollsBackHistoryAndQueuedNotification() {
        voucherRepo.saveAndFlush(Voucher.builder().code("ROLLBACKEND").discountAmount(BigDecimal.ONE).build());
        var request = orderRequest("ROLLBACKEND");
        org.mockito.Mockito.when(mapper.toResponse(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new IllegalStateException("Response failed"));
        assertThrows(IllegalStateException.class, () -> orderService.createOrder(request, null));
        assertEquals(0, orders.count());
        assertEquals(5, products.findById(request.getItems().getFirst().getProductId()).orElseThrow().getStock());
        assertEquals(0, voucherRepo.findByCodeIgnoreCase("ROLLBACKEND").orElseThrow().getCurrentUsage());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM email_outbox", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM order_approval_history", Integer.class));
    }

    @Test
    void rejectionStillRequiresReasonAndRestoresStockWithoutReturningVoucher() {
        voucherRepo.saveAndFlush(Voucher.builder().code("REJECT").discountAmount(BigDecimal.ONE).build());
        var request = orderRequest("REJECT");
        orderService.createOrder(request, null);
        Long orderId = orders.findAll().getFirst().getId();
        var statusChange = com.example.ecommerce.dto.request.order.UpdateOrderStatusRequest.builder()
                .status(OrderStatus.REJECTED).build();
        assertThrows(DataConstraintException.class, () -> orderService.updateOrderStatus(orderId, statusChange, null));
        assertEquals(OrderStatus.PENDING, orders.findById(orderId).orElseThrow().getStatus());
        assertEquals(2, products.findById(request.getItems().getFirst().getProductId()).orElseThrow().getStock());
        statusChange.setNote("Out of scope");
        orderService.updateOrderStatus(orderId, statusChange, null);
        assertEquals(OrderStatus.REJECTED, orders.findById(orderId).orElseThrow().getStatus());
        assertEquals(5, products.findById(request.getItems().getFirst().getProductId()).orElseThrow().getStock());
        assertEquals(1, voucherRepo.findByCodeIgnoreCase("REJECT").orElseThrow().getCurrentUsage());
    }

    @Test
    void buyerCancellationKeepsOwnershipStockAndNotifications() {
        users.saveAndFlush(User.builder().username("buyer").password("test-only")
                .role(com.example.ecommerce.enums.Role.USER).build());
        var request = orderRequest(null);
        orderService.createOrder(request, "buyer");
        Long orderId = orders.findAll().getFirst().getId();
        orderService.cancelOrderByUser(orderId, "buyer");
        assertEquals(OrderStatus.CANCELLED, orders.findById(orderId).orElseThrow().getStatus());
        assertEquals(5, products.findById(request.getItems().getFirst().getProductId()).orElseThrow().getStock());
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM user_notification", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM email_outbox", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM order_approval_history", Integer.class));
    }

    @Test
    void dashboardKeepsLowStockThresholdSortAndTenProductLimit() {
        for (int i = 0; i < 12; i++) {
            products.saveAndFlush(Product.builder().name("Low " + i).price(BigDecimal.ONE).stock(i % 6)
                    .status(i == 0 ? "INACTIVE" : "ACTIVE").build());
        }
        products.saveAndFlush(Product.builder().name("Enough").price(BigDecimal.ONE).stock(6).build());
        var low = reports.getDashboardReport().getLowStockProducts();
        assertEquals(10, low.size());
        assertTrue(low.stream().allMatch(p -> p.getStock() <= 5));
        assertTrue(low.stream().anyMatch(p -> p.getName().equals("Low 0")));
        for (int i = 1; i < low.size(); i++) assertTrue(low.get(i - 1).getStock() <= low.get(i).getStock());
    }

    @Test
    void req01MergePatchDeleteAndFirstPriceSnapshot() {
        users.saveAndFlush(User.builder().username("buyer").password("test-only").role(com.example.ecommerce.enums.Role.USER).build());
        var request = orderRequest(null);
        orderService.createOrder(request, "buyer");
        Long id = orders.findAll().getFirst().getId();
        Long productId = request.getItems().getFirst().getProductId();
        Product product = products.findById(productId).orElseThrow();
        product.setPrice(new BigDecimal("999"));
        products.saveAndFlush(product);
        itemService.add(id, productId, 1, "buyer");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM order_item", Integer.class));
        assertEquals(4, jdbc.queryForObject("SELECT quantity FROM order_item", Integer.class));
        assertEquals(0, new BigDecimal("493.80").compareTo(orders.findById(id).orElseThrow().getTotalAmount()));
        itemService.update(id, productId, 2, "buyer");
        assertEquals(3, products.findById(productId).orElseThrow().getStock());
        assertEquals(0, new BigDecimal("246.90").compareTo(orders.findById(id).orElseThrow().getTotalAmount()));
        itemService.delete(id, productId, "buyer");
        assertEquals(5, products.findById(productId).orElseThrow().getStock());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM order_item", Integer.class));
    }

    @Test
    void req01StockAndQuantityErrorsRollback() {
        users.saveAndFlush(User.builder().username("buyer").password("test-only").role(com.example.ecommerce.enums.Role.USER).build());
        var request = orderRequest(null);
        orderService.createOrder(request, "buyer");
        Long id = orders.findAll().getFirst().getId(), productId = request.getItems().getFirst().getProductId();
        var stock = assertThrows(com.example.ecommerce.exception.BusinessRuleException.class, () -> itemService.add(id, productId, 3, "buyer"));
        assertEquals("INSUFFICIENT_STOCK", stock.getCode());
        var quantity = assertThrows(com.example.ecommerce.exception.BusinessRuleException.class, () -> itemService.add(id, productId, 99, "buyer"));
        assertEquals("QUANTITY_LIMIT_EXCEEDED", quantity.getCode());
        assertEquals(3, jdbc.queryForObject("SELECT quantity FROM order_item", Integer.class));
        assertEquals(2, products.findById(productId).orElseThrow().getStock());
    }

    @Test
    void req01ConcurrentAddsNeverCreateDuplicateItems() throws Exception {
        users.saveAndFlush(User.builder().username("buyer").password("test-only").role(com.example.ecommerce.enums.Role.USER).build());
        var request = orderRequest(null);
        orderService.createOrder(request, "buyer");
        Long id = orders.findAll().getFirst().getId(), productId = request.getItems().getFirst().getProductId();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> itemService.add(id, productId, 1, "buyer"));
            var b = pool.submit(() -> itemService.add(id, productId, 1, "buyer"));
            a.get(10, TimeUnit.SECONDS); b.get(10, TimeUnit.SECONDS);
        }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM order_item", Integer.class));
        assertEquals(5, jdbc.queryForObject("SELECT quantity FROM order_item", Integer.class));
        assertEquals(0, products.findById(productId).orElseThrow().getStock());
    }

    private Long buyerOrder() {
        users.saveAndFlush(User.builder().username("buyer").password("test-only").role(com.example.ecommerce.enums.Role.USER).build());
        orderService.createOrder(orderRequest(null), "buyer");
        return orders.findAll().getFirst().getId();
    }

    private com.example.ecommerce.dto.request.order.PaymentCallbackRequest callback(com.example.ecommerce.dto.response.CheckoutResponse receipt,String result) {
        return new com.example.ecommerce.dto.request.order.PaymentCallbackRequest(receipt.paymentId(),receipt.orderId(),receipt.amount(),result,
                paymentSignatures.sign(receipt.paymentId(),receipt.orderId(),receipt.amount(),result));
    }

    @Test
    void req02IdempotencyKeepsOriginalReceiptAndRejectsReuse() {
        Long id=buyerOrder();
        String key=java.util.UUID.randomUUID().toString();
        var receipt=checkout.checkout(id,key,"buyer");
        assertEquals(receipt,checkout.checkout(id,key,"buyer"));
        assertEquals(1,paymentRepo.count());
        assertEquals(1,stateHistory.findByOrderIdOrderByCreatedAtAscIdAsc(id).size());
        orderService.createOrder(orderRequest(null),"buyer");
        Long another=orders.findAll().stream().filter(o->!o.getId().equals(id)).findFirst().orElseThrow().getId();
        var reused=assertThrows(com.example.ecommerce.exception.BusinessRuleException.class,()->checkout.checkout(another,key,"buyer"));
        assertEquals("IDEMPOTENCY_KEY_REUSED",reused.getCode());
        assertEquals("IDEMPOTENCY_KEY_REQUIRED",assertThrows(com.example.ecommerce.exception.BusinessRuleException.class,
                ()->checkout.checkout(id,null,"buyer")).getCode());
    }

    @Test
    void referenceCachePreservesMetadataAndReducesDatabaseQueries() throws Exception {
        class CountingJdbc extends JdbcTemplate {
            int reads;
            CountingJdbc() { super(jdbc.getDataSource()); }
            @Override public <T> java.util.List<T> query(String sql,org.springframework.jdbc.core.RowMapper<T> mapper,Object... args) {
                reads++;
                return super.query(sql,mapper,args);
            }
        }
        CountingJdbc uncachedJdbc = new CountingJdbc(), cachedJdbc = new CountingJdbc();
        var uncached = new ReportDefinitionRepository(uncachedJdbc,false,java.time.Duration.ofMinutes(5),128);
        var cached = new ReportDefinitionRepository(cachedJdbc,true,java.time.Duration.ofMinutes(5),128);
        var expected = uncached.find("RPT_REVENUE_DAILY");
        assertEquals(expected,cached.find("RPT_REVENUE_DAILY"));
        uncachedJdbc.reads=0; cachedJdbc.reads=0;
        long before=System.nanoTime();
        for(int i=0;i<100;i++) assertEquals(expected,uncached.find("RPT_REVENUE_DAILY"));
        long beforeNanos=System.nanoTime()-before;
        long after=System.nanoTime();
        for(int i=0;i<100;i++) assertEquals(expected,cached.find("RPT_REVENUE_DAILY"));
        long afterNanos=System.nanoTime()-after;
        assertEquals(200,uncachedJdbc.reads); assertEquals(0,cachedJdbc.reads);
        var dir=java.nio.file.Path.of("build/review"); java.nio.file.Files.createDirectories(dir);
        java.nio.file.Files.writeString(dir.resolve("metadata-cache-benchmark.json"),
                "{\"requests\":100,\"uncachedQueries\":200,\"warmCachedQueries\":0,\"uncachedMs\":"+beforeNanos/1_000_000.0+
                ",\"warmCachedMs\":"+afterNanos/1_000_000.0+",\"dataEqual\":true}");
    }

    @Test
    void req02ConcurrentCheckoutCreatesOnePaymentAndReceipt() throws Exception {
        Long id = buyerOrder();
        String key = java.util.UUID.randomUUID().toString();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> { start.await(); return checkout.checkout(id,key,"buyer"); });
            var second = workers.submit(() -> { start.await(); return checkout.checkout(id,key,"buyer"); });
            start.countDown();
            assertEquals(first.get(10,TimeUnit.SECONDS), second.get(10,TimeUnit.SECONDS));
        }
        assertEquals(1,paymentRepo.count());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM checkout_request",Integer.class));
        assertEquals(1,stateHistory.findByOrderIdOrderByCreatedAtAscIdAsc(id).size());
    }

    @Test
    void req02SuccessReplayAndTamperedAmount() {
        Long id=buyerOrder();
        var receipt=checkout.checkout(id,java.util.UUID.randomUUID().toString(),"buyer");
        var request=callback(receipt,"SUCCESS");
        var tampered=new com.example.ecommerce.dto.request.order.PaymentCallbackRequest(request.paymentId(),id,BigDecimal.ONE,"SUCCESS",request.signature());
        assertEquals("INVALID_SIGNATURE",assertThrows(com.example.ecommerce.exception.BusinessRuleException.class,()->paymentService.callback(tampered)).getCode());
        var wrongAmount = new com.example.ecommerce.dto.request.order.PaymentCallbackRequest(request.paymentId(),id,BigDecimal.ONE,"SUCCESS",
                paymentSignatures.sign(request.paymentId(),id,BigDecimal.ONE,"SUCCESS"));
        assertEquals("AMOUNT_MISMATCH",assertThrows(com.example.ecommerce.exception.BusinessRuleException.class,
                () -> paymentService.callback(wrongAmount)).getCode());
        assertEquals(OrderStatus.AWAITING_PAYMENT,orders.findById(id).orElseThrow().getStatus());
        paymentService.callback(request);
        paymentService.callback(request);
        assertEquals(OrderStatus.PAID,orders.findById(id).orElseThrow().getStatus());
        assertNotNull(orders.findById(id).orElseThrow().getPaidAt());
        assertEquals(2,stateHistory.findByOrderIdOrderByCreatedAtAscIdAsc(id).size());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE template='ORDER_PAID'",Integer.class));
        assertEquals("SUCCESS",paymentRepo.findById(receipt.paymentId()).orElseThrow().getStatus());
        assertEquals(receipt,checkout.checkout(id,jdbc.queryForObject("SELECT idempotency_key FROM checkout_request",String.class),"buyer"));
    }

    @Test
    void req02FailureReturnsStockOnceAndLateSuccessNeedsRefund() {
        Long id=buyerOrder();
        var receipt=checkout.checkout(id,java.util.UUID.randomUUID().toString(),"buyer");
        paymentService.callback(callback(receipt,"FAILED"));
        paymentService.callback(callback(receipt,"FAILED"));
        assertEquals(OrderStatus.CANCELLED,orders.findById(id).orElseThrow().getStatus());
        assertEquals(5,products.findAll().getFirst().getStock());
        paymentService.callback(callback(receipt,"SUCCESS"));
        assertEquals("REFUND_REQUIRED",paymentRepo.findById(receipt.paymentId()).orElseThrow().getStatus());
        assertEquals(5,products.findAll().getFirst().getStock());
        assertEquals(2,stateHistory.findByOrderIdOrderByCreatedAtAscIdAsc(id).size());
    }

    @Test
    void req02TimeoutAndSuccessRaceOnlyRestoresStockOnce() throws Exception {
        Long id=buyerOrder();
        var receipt=checkout.checkout(id,java.util.UUID.randomUUID().toString(),"buyer");
        jdbc.update("UPDATE payment SET expires_at=now()-interval '1 second' WHERE id=?",receipt.paymentId());
        try(ExecutorService pool=Executors.newFixedThreadPool(2)) {
            var a=pool.submit(()->paymentService.expire(receipt.paymentId()));
            var b=pool.submit(()->paymentService.callback(callback(receipt,"SUCCESS")));
            a.get(10,TimeUnit.SECONDS); b.get(10,TimeUnit.SECONDS);
        }
        assertEquals(OrderStatus.CANCELLED,orders.findById(id).orElseThrow().getStatus());
        assertEquals("REFUND_REQUIRED",paymentRepo.findById(receipt.paymentId()).orElseThrow().getStatus());
        assertEquals(5,products.findAll().getFirst().getStock());
        assertEquals(2,stateHistory.findByOrderIdOrderByCreatedAtAscIdAsc(id).size());
    }

    @Test
    void req03PaidHtmlSnapshotDedupAndResendRules() {
        Long id=buyerOrder();
        var receipt=checkout.checkout(id,java.util.UUID.randomUUID().toString(),"buyer");
        paymentService.callback(callback(receipt,"SUCCESS"));
        paymentService.callback(callback(receipt,"SUCCESS"));
        String html=jdbc.queryForObject("SELECT body FROM email_outbox WHERE template='ORDER_PAID'",String.class);
        assertTrue(html.contains("Buyer")); assertTrue(html.contains("UTC+7")); assertTrue(html.contains("₫")); assertTrue(html.contains("<table"));
        Long mailId=jdbc.queryForObject("SELECT id FROM email_outbox WHERE template='ORDER_PAID'",Long.class);
        assertEquals("EMAIL_NOT_RESENDABLE",assertThrows(com.example.ecommerce.exception.BusinessRuleException.class,()->outbox.resend(mailId)).getCode());
        jdbc.update("UPDATE email_outbox SET status='FAILED',attempts=5 WHERE id=?",mailId);
        outbox.resend(mailId);
        assertEquals("PENDING",jdbc.queryForObject("SELECT status FROM email_outbox WHERE id=?",String.class,mailId));
        assertEquals(0,jdbc.queryForObject("SELECT attempts FROM email_outbox WHERE id=?",Integer.class,mailId));
        assertEquals(html,jdbc.queryForObject("SELECT body FROM email_outbox WHERE id=?",String.class,mailId));
    }

    private void reportSeed() {
        jdbc.update("INSERT INTO customer(id,name,email,status) VALUES(1,'Nguyễn Văn An','an@example.com','ACTIVE'),(2,'Trần Thị Bình','binh@example.com','ACTIVE')");
        jdbc.update("INSERT INTO product(id,name,price,stock,status,version,category) VALUES(10,'iPhone 16 128GB',22990000,10,'ACTIVE',0,'OTHER'),(20,'Ốp lưng iPhone 16',190000,100,'ACTIVE',0,'OTHER'),(30,'AirPods Pro 2',5990000,0,'ACTIVE',0,'OTHER'),(40,'iPhone 13',13990000,5,'INACTIVE',0,'OTHER')");
        jdbc.update("""
            INSERT INTO orders(id,customer_id,total_amount,status,version,paid_at,created_at) VALUES
            (201,1,45980000,'COMPLETED',0,'2026-10-01 03:00',now()),
            (202,2,190000,'COMPLETED',0,'2026-10-01 23:30',now()),
            (203,1,22990000,'CONFIRMED',0,'2026-10-03 01:15',now()),
            (204,2,5990000,'CANCELLED',0,'2026-10-03 02:00',now()),
            (205,2,380000,'AWAITING_PAYMENT',0,null,now())
            """);
        jdbc.update("INSERT INTO order_item(order_id,product_id,quantity,unit_price,subtotal) VALUES(201,10,2,22990000,45980000),(202,20,1,190000,190000),(203,10,1,22990000,22990000),(204,30,1,5990000,5990000),(205,20,2,190000,380000)");
    }

    @Test
    void req04JasperPdfAndNumericXlsxUsePaymentTimezoneAndEmptyDays() throws Exception {
        reportSeed();
        Map<String,Object> params=Map.of("fromDate","2026-10-01","toDate","2026-10-04");
        var pdf=jasper.export("RPT_REVENUE_DAILY","PDF",params);
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("build/review"));
        java.nio.file.Files.write(java.nio.file.Path.of("build/review/revenue-sample.pdf"),pdf.bytes());
        assertEquals("RPT_REVENUE_DAILY_20261001_20261004.pdf",pdf.filename());
        try(var reader=new com.lowagie.text.pdf.PdfReader(pdf.bytes())) {
            String text=new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(text.contains("BÁO CÁO DOANH THU"),text);
            assertTrue(text.contains("02/10/2026"),text);
            assertTrue(text.contains("04/10/2026"),text);
            assertTrue(text.contains("69.160.000"),text);
        }
        var xlsx=jasper.export("RPT_REVENUE_DAILY","XLSX",params);
        java.nio.file.Files.write(java.nio.file.Path.of("build/review/revenue-sample.xlsx"),xlsx.bytes());
        try(var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(xlsx.bytes()))) {
            boolean total=false,secondDay=false;
            for(var row:book.getSheetAt(0)) for(var cell:row) if(cell.getCellType()==org.apache.poi.ss.usermodel.CellType.NUMERIC) {
                if(cell.getNumericCellValue()==69160000) total=true;
                if(cell.getNumericCellValue()==190000) secondDay=true;
            }
            assertTrue(total); assertTrue(secondDay);
        }
        var filtered=jasper.export("RPT_REVENUE_DAILY","PDF",Map.of("fromDate","2026-10-01","toDate","2026-10-04","customerId",1,"minAmount","20000000"));
        try(var reader=new com.lowagie.text.pdf.PdfReader(filtered.bytes())) {
            assertTrue(new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1).contains("68.970.000"));
        }
    }

    @Test
    void req04ReturnsAllMetadataErrorsAndSupportsDecimalWithoutSpecialJavaCode() {
        var definition=definitions.find("RPT_REVENUE_DAILY");
        var invalid=assertThrows(com.example.ecommerce.exception.ReportParamsException.class,()->paramValidator.validate(definition,
                Map.of("toDate","07/10/2026","customerId","abc")));
        assertEquals(3,invalid.getErrors().size());
        assertTrue(invalid.getErrors().stream().anyMatch(e->e.get("reason").equals("REQUIRED")));
        assertTrue(invalid.getErrors().stream().anyMatch(e->e.get("reason").equals("INVALID_FORMAT")));
        var reversed=assertThrows(com.example.ecommerce.exception.ReportParamsException.class,()->paramValidator.validate(definition,Map.of("fromDate","2026-10-05","toDate","2026-10-01")));
        assertEquals("RANGE_INVALID",reversed.getErrors().getFirst().get("reason"));
        var tooLong=assertThrows(com.example.ecommerce.exception.ReportParamsException.class,()->paramValidator.validate(definition,Map.of("fromDate","2026-01-01","toDate","2026-12-31")));
        assertEquals("RANGE_TOO_LONG",tooLong.getErrors().getFirst().get("reason"));
        var missing=assertThrows(com.example.ecommerce.exception.ReportParamsException.class,()->paramValidator.validate(definition,Map.of("fromDate","2026-10-01","toDate","2026-10-04","customerId",999)));
        assertEquals("NOT_FOUND",missing.getErrors().getFirst().get("reason"));
        assertEquals(new BigDecimal("1.25"),paramValidator.validate(definition,Map.of("fromDate","2026-10-01","toDate","2026-10-04","minAmount","1.25")).get("minAmount"));
    }

    @Test
    void req05DataUsesUtcPlusSevenPaidStatusesAndActiveLowStock() {
        reportSeed();
        assertEquals(0,new BigDecimal("190000").compareTo(dashboardData.revenueToday(java.time.LocalDate.parse("2026-10-02"))));
        assertEquals(6,dashboardData.orderCountByStatus().size());
        assertEquals(0L,dashboardData.orderCountByStatus().get("PAID"));
        var top=dashboardData.top5Products(java.time.LocalDate.parse("2026-10-04"));
        assertEquals(10L,top.getFirst().productId()); assertEquals(3,top.getFirst().quantitySold());
        assertEquals(1,dashboardData.lowStockProducts().size());
        assertEquals(30L,dashboardData.lowStockProducts().getFirst().productId());
    }

    @Test
    void req03FailureAfterPaidRollsBackPaymentHistoryAndOutbox() {
        Long id=buyerOrder();
        var receipt=checkout.checkout(id,java.util.UUID.randomUUID().toString(),"buyer");
        org.springframework.test.util.ReflectionTestUtils.setField(paidOutbox,"failAfterPaid",true);
        try { assertThrows(IllegalStateException.class,()->paymentService.callback(callback(receipt,"SUCCESS"))); }
        finally { org.springframework.test.util.ReflectionTestUtils.setField(paidOutbox,"failAfterPaid",false); }
        assertEquals(OrderStatus.AWAITING_PAYMENT,orders.findById(id).orElseThrow().getStatus());
        assertNull(orders.findById(id).orElseThrow().getPaidAt());
        assertEquals("PENDING",paymentRepo.findById(receipt.paymentId()).orElseThrow().getStatus());
        assertEquals(1,stateHistory.findByOrderIdOrderByCreatedAtAscIdAsc(id).size());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE template='ORDER_PAID'",Integer.class));
    }
}
