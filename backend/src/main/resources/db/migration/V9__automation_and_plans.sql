-- Limits are set by whoever runs the service (scripts/tenant.sh). Empty means no limit.
alter table tenant
    add column plan text not null default 'PILOT',
    add column max_users integer check (max_users > 0),
    add column max_products integer check (max_products > 0),
    add column max_ai_jobs integer check (max_ai_jobs >= 0),
    add column suspended boolean not null default false;

create function enforce_user_limit() returns trigger language plpgsql as $$
declare lim integer;
begin
    if new.active then
        select max_users into lim from tenant where id = new.tenant_id for update;
        if lim is not null and (select count(*) from app_user where tenant_id = new.tenant_id and active and id <> new.id) >= lim then
            raise exception 'PLAN_LIMIT: Your plan allows % active team members.', lim using errcode = 'check_violation';
        end if;
    end if;
    return new;
end $$;
create trigger app_user_limit before insert or update of active on app_user for each row execute function enforce_user_limit();

create function enforce_product_limit() returns trigger language plpgsql as $$
declare lim integer;
begin
    select max_products into lim from tenant where id = new.tenant_id;
    if lim is not null and (select count(*) from product where tenant_id = new.tenant_id) >= lim then
        raise exception 'PLAN_LIMIT: Your plan allows % products.', lim using errcode = 'check_violation';
    end if;
    return new;
end $$;
create trigger product_limit before insert on product for each row execute function enforce_product_limit();

-- AI work over the allowance is not queued. Capturing and reviewing carry on without it.
create function enforce_ai_limit() returns trigger language plpgsql as $$
declare lim integer;
begin
    select max_ai_jobs into lim from tenant where id = new.tenant_id;
    if lim is not null and (select count(*) from ai_job where tenant_id = new.tenant_id
                            and created_at >= date_trunc('month', now())) >= lim then
        return null;
    end if;
    return new;
end $$;
create trigger ai_job_limit before insert on ai_job for each row execute function enforce_ai_limit();

create table automation (
    tenant_id uuid not null references tenant(id),
    kind      text not null check (kind in ('LOW_STOCK','WAITING_ENQUIRY','NEW_ORDER')),
    primary key (tenant_id, kind)
);
alter table automation enable row level security;
alter table automation force row level security;
create policy tenant_isolation on automation using (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    with check (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
grant select, insert, delete on automation to "${appRole}";

alter table work_task add column auto_key text;
create unique index work_task_auto on work_task (tenant_id, auto_key) where status = 'OPEN' and auto_key is not null;
