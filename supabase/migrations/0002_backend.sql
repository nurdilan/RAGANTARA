create function handle_new_user() returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into profiles (id, name) values (new.id, left(coalesce(nullif(split_part(new.email,'@',1),''),'Atlet'),80));
  return new;
end $$;
create trigger on_auth_user_created after insert on auth.users for each row execute function handle_new_user();

create function delete_account() returns void language sql security definer set search_path = public as $$
  delete from auth.users where id = auth.uid()
$$;

create function weekly_stats() returns table(total_m numeric, total_s bigint, jumlah bigint)
language sql stable security invoker set search_path = public as $$
  select coalesce(sum(distance_m),0), coalesce(sum(moving_s),0), count(*)
  from activities where user_id = auth.uid() and started_at >= now() - interval '7 days'
$$;

revoke execute on function delete_account(), weekly_stats(), handle_new_user() from public, anon;
revoke execute on function handle_new_user() from authenticated;
grant execute on function delete_account(), weekly_stats() to authenticated;
