-- Idempotent database initialization script for EventHub microservices.
-- Creates one isolated PostgreSQL database per microservice if it does not already exist.

SELECT 'CREATE DATABASE eventhub_users'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'eventhub_users')\gexec

SELECT 'CREATE DATABASE eventhub_events'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'eventhub_events')\gexec

SELECT 'CREATE DATABASE eventhub_bookings'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'eventhub_bookings')\gexec

SELECT 'CREATE DATABASE eventhub_payments'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'eventhub_payments')\gexec

SELECT 'CREATE DATABASE eventhub_notifications'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'eventhub_notifications')\gexec
