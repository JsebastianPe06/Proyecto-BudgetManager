-- Categorías: las del sistema (user_id NULL) y las personalizadas de cada usuario.
-- Las tablas transactions y category_limits siguen guardando el NOMBRE de la categoría,
-- así los datos que ya existen (NECESIDADES, OCIO, CULTURA, EXTRAS) siguen funcionando.
CREATE TABLE categories (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id  BIGINT,                          -- NULL = categoría del sistema
    name     TEXT NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE (user_id, name)
);

INSERT INTO categories (user_id, name) VALUES (NULL, 'NECESIDADES');
INSERT INTO categories (user_id, name) VALUES (NULL, 'OCIO');
INSERT INTO categories (user_id, name) VALUES (NULL, 'CULTURA');
INSERT INTO categories (user_id, name) VALUES (NULL, 'EXTRAS');
