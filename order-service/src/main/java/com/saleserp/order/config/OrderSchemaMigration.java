package com.saleserp.order.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderSchemaMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OrderSchemaMigration.class);

    private final JdbcTemplate jdbcTemplate;

    public OrderSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        String databaseProductName = jdbcTemplate.execute((ConnectionCallback<String>) connection ->
                connection.getMetaData().getDatabaseProductName()
        );
        if (!"PostgreSQL".equalsIgnoreCase(databaseProductName)) {
            return;
        }

        migrateOrdersTable();
        migrateInvoicesTable();
    }

    private void migrateOrdersTable() {
        jdbcTemplate.execute("alter table orders add column if not exists payment_method varchar(40)");
        jdbcTemplate.execute("update orders set payment_method = 'CASH_ON_DELIVERY' where payment_method is null");
        jdbcTemplate.execute("alter table orders alter column payment_method set default 'CASH_ON_DELIVERY'");
        jdbcTemplate.execute("alter table orders alter column payment_method set not null");

        jdbcTemplate.execute("alter table orders add column if not exists payment_status varchar(30)");
        jdbcTemplate.execute("update orders set payment_status = 'PENDING' where payment_status is null");
        jdbcTemplate.execute("alter table orders alter column payment_status set default 'PENDING'");
        jdbcTemplate.execute("alter table orders alter column payment_status set not null");

        jdbcTemplate.execute("alter table orders drop constraint if exists orders_status_check");
        jdbcTemplate.execute("""
                alter table orders add constraint orders_status_check
                check (status in ('PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED'))
                """);
        log.info("Order table schema is up to date");
    }

    private void migrateInvoicesTable() {
        jdbcTemplate.execute("""
                create table if not exists invoices (
                    id bigserial primary key,
                    invoice_number varchar(40) not null,
                    order_id bigint not null,
                    customer_id bigint not null,
                    customer_name varchar(160) not null,
                    customer_email varchar(180) not null,
                    status varchar(30) not null,
                    subtotal numeric(19, 2) not null,
                    gst_total numeric(19, 2) not null,
                    total_amount numeric(19, 2) not null,
                    issued_at timestamp with time zone not null,
                    due_at timestamp with time zone,
                    paid_at timestamp with time zone,
                    created_at timestamp with time zone not null,
                    updated_at timestamp with time zone not null
                )
                """);
        jdbcTemplate.execute("""
                create table if not exists invoice_items (
                    id bigserial primary key,
                    invoice_id bigint not null,
                    product_id bigint not null,
                    product_name varchar(180) not null,
                    sku varchar(80) not null,
                    quantity integer not null,
                    unit_price numeric(19, 2) not null,
                    taxable_amount numeric(19, 2) not null,
                    gst_percent numeric(5, 2) not null,
                    gst_amount numeric(19, 2) not null,
                    line_total numeric(19, 2) not null
                )
                """);
        jdbcTemplate.execute("alter table invoices drop constraint if exists uk_invoices_invoice_number");
        jdbcTemplate.execute("alter table invoices add constraint uk_invoices_invoice_number unique (invoice_number)");
        jdbcTemplate.execute("alter table invoices drop constraint if exists uk_invoices_order_id");
        jdbcTemplate.execute("alter table invoices add constraint uk_invoices_order_id unique (order_id)");
        jdbcTemplate.execute("alter table invoice_items drop constraint if exists fk_invoice_items_invoice");
        jdbcTemplate.execute("alter table invoice_items add constraint fk_invoice_items_invoice foreign key (invoice_id) references invoices(id) on delete cascade");
        jdbcTemplate.execute("alter table invoices drop constraint if exists invoices_status_check");
        jdbcTemplate.execute("""
                alter table invoices add constraint invoices_status_check
                check (status in ('DRAFT', 'ISSUED', 'PAID', 'CANCELLED'))
                """);
        log.info("Invoice table schema is up to date");
    }
}
