-- V401: licence levels and payment statuses (fixed reference data, not test data).

INSERT INTO licence_level (code, name, monthly_price, max_vehicles, max_drivers, max_active_orders) VALUES
                                                                                                        ('BASIC',        'Basic',         49.00,   5,  10,   50),
                                                                                                        ('PROFESSIONAL', 'Professional', 149.00,  25,  50,  250),
                                                                                                        ('ENTERPRISE',   'Enterprise',   399.00, 100, 200, 1000);

INSERT INTO payment_status (status_code, description) VALUES
                                                          ('OPEN',    'Invoice sent, not yet paid, not yet due'),
                                                          ('PAID',    'Invoice has been paid'),
                                                          ('OVERDUE', 'Due date has passed and the invoice is still unpaid');