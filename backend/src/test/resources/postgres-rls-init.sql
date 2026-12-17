CREATE ROLE tenantly_app LOGIN PASSWORD 'tenantly_app_test' NOSUPERUSER NOBYPASSRLS;
GRANT CONNECT ON DATABASE tenantly TO tenantly_app;
GRANT USAGE ON SCHEMA public TO tenantly_app;
