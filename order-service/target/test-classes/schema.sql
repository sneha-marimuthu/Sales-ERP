create table if not exists users (
    id bigint primary key,
    name varchar(120) not null,
    email varchar(160) not null unique,
    password varchar(255) not null,
    created_at timestamp with time zone not null,
    role varchar(30) not null
);

insert into users (id, name, email, password, created_at, role)
values
    (7, 'Admin User', 'admin@example.com', '$2a$10$testtesttesttesttesttesttesttesttesttesttesttesttest', current_timestamp, 'ADMIN'),
    (8, 'Customer User', 'customer@example.com', '$2a$10$testtesttesttesttesttesttesttesttesttesttesttesttest', current_timestamp, 'CUSTOMER');
