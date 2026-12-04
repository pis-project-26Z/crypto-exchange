-- Accounts for local development only (dev profile). Password: devpassword
INSERT INTO users (email, password_hash)
VALUES ('dev@example.com', '{bcrypt}$2a$10$CXEehwhMSEF0K7vEaxgMbOImtiKyYSv4Zm.UozdmFUVkPQlNZVGni')
ON CONFLICT (email) DO NOTHING;
