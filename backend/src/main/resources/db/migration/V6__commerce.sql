alter table tenant add column store_on boolean not null default false,
    add column delivery_on boolean not null default false,
    add column delivery_fee numeric(10,2) not null default 0 check (delivery_fee >= 0),
    add column loyalty_rate numeric(5,2) not null default 0 check (loyalty_rate >= 0 and loyalty_rate <= 100),
    add column next_order bigint not null default 1;

alter table stock_movement drop constraint stock_movement_kind_check,
    add constraint stock_movement_kind_check check (kind in ('OPENING','RECEIPT','ADJUSTMENT','DAMAGE','RETURN','SALE'));

create table shop_order (
    tenant_id    uuid not null references tenant(id),
    id           uuid not null,
    request_id   uuid not null,
    number       bigint not null,
    customer_id  uuid not null,
    status       text not null default 'NEW' check (status in ('NEW','CONFIRMED','FULFILLED','CANCELLED')),
    fulfilment   text not null check (fulfilment in ('PICKUP','DELIVERY')),
    address      text not null default '',
    delivery_fee numeric(10,2) not null default 0,
    total        numeric(14,2) not null,
    paid         boolean not null default false,
    created_at   timestamptz not null default now(),
    primary key (tenant_id, id),
    unique (tenant_id, request_id),
    foreign key (tenant_id, customer_id) references customer (tenant_id, id)
);

create table order_line (
    tenant_id  uuid not null,
    order_id   uuid not null,
    product_id uuid not null,
    title      text not null,
    price      numeric(12,2) not null,
    quantity   integer not null check (quantity > 0),
    primary key (tenant_id, order_id, product_id),
    foreign key (tenant_id, order_id) references shop_order (tenant_id, id),
    foreign key (tenant_id, product_id) references product (tenant_id, id)
);

create table loyalty_entry (
    tenant_id   uuid not null,
    id          bigint generated always as identity,
    customer_id uuid not null,
    points      integer not null,
    reason      text not null,
    order_id    uuid,
    user_id     uuid not null,
    at          timestamptz not null default clock_timestamp(),
    primary key (tenant_id, id),
    unique (tenant_id, order_id),
    foreign key (tenant_id, customer_id) references customer (tenant_id, id)
);

create table enquiry (
    tenant_id   uuid not null,
    id          uuid not null,
    customer_id uuid not null,
    product_id  uuid,
    message     text not null,
    done        boolean not null default false,
    at          timestamptz not null default now(),
    primary key (tenant_id, id),
    foreign key (tenant_id, customer_id) references customer (tenant_id, id),
    foreign key (tenant_id, product_id) references product (tenant_id, id)
);

do $$
declare t text;
begin
    foreach t in array array['shop_order','order_line','loyalty_entry','enquiry'] loop
        execute format('alter table %I enable row level security', t);
        execute format('alter table %I force row level security', t);
        execute format('create policy tenant_isolation on %I using (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) with check (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    end loop;
end $$;
grant select, insert, update on shop_order, enquiry to "${appRole}";
grant select, insert on order_line, loyalty_entry to "${appRole}";
