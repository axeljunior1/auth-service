INSERT INTO roles (name) VALUES ('USER'), ('ADMIN');

INSERT INTO permissions (name) VALUES ('user:read'), ('user:write'), ('user:delete');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name = 'USER' AND p.name IN ('user:read');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name = 'ADMIN' AND p.name IN ('user:read', 'user:write', 'user:delete');
