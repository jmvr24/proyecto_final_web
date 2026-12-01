-- Repeatable idempotent demo catalog loaded only when the "demo" Spring profile is active.
-- Covers all six storefront menu categories using versioned static images under /images/.

INSERT INTO products (name, brand, category, price, description, created_at, image_file_name, quantity)
SELECT 'Parrillada Campestre',
       'Avenida Rivera',
       'Carnes',
       65000.00,
       'Cortes seleccionados de res, cerdo y pollo a la parrilla con chorizo, papa a la francesa y ensalada fresca.',
       CURRENT_TIMESTAMP,
       '/images/platoComida1_parillada.jpg',
       20
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = 'Parrillada Campestre');

INSERT INTO products (name, brand, category, price, description, created_at, image_file_name, quantity)
SELECT 'Pollo Entero Cabaña',
       'Avenida Rivera',
       'Pollos',
       58500.00,
       'Pollo entero dorado de la casa acompañado de papa a la francesa y ensalada fresca.',
       CURRENT_TIMESTAMP,
       '/images/platoComida2_polloFrito.jpg',
       25
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = 'Pollo Entero Cabaña');

INSERT INTO products (name, brand, category, price, description, created_at, image_file_name, quantity)
SELECT 'Bocachico Viudo',
       'Avenida Rivera',
       'Pescados',
       58500.00,
       'Tradicional bocachico viudo servido con consomé, arroz blanco, yuca, papa, plátano y hogao.',
       CURRENT_TIMESTAMP,
       '/images/platoComida3_bocachico.jpg',
       15
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = 'Bocachico Viudo');

INSERT INTO products (name, brand, category, price, description, created_at, image_file_name, quantity)
SELECT 'Mollejas Fritas',
       'Avenida Rivera',
       'Entradas',
       24000.00,
       'Crocantes mollejas fritas sazonadas al estilo tradicional, ideales para compartir como entrada.',
       CURRENT_TIMESTAMP,
       '/images/platoComida4_mollejasFritas.jpg',
       30
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = 'Mollejas Fritas');

INSERT INTO products (name, brand, category, price, description, created_at, image_file_name, quantity)
SELECT 'Cazuela de Mariscos',
       'Avenida Rivera',
       'Cazuelas',
       54000.00,
       'Cremosa cazuela con mezcla de mariscos frescos acompañada de arroz con coco y patacones.',
       CURRENT_TIMESTAMP,
       '/images/platoComida5_cazuelaMariscos.jpeg',
       18
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = 'Cazuela de Mariscos');

INSERT INTO products (name, brand, category, price, description, created_at, image_file_name, quantity)
SELECT 'Arroz con Pollo',
       'Avenida Rivera',
       'Arroces',
       32000.00,
       'Clásico arroz con pollo desmechado, verduras salteadas, papa a la francesa y ensalada.',
       CURRENT_TIMESTAMP,
       '/images/platoComida6_arrozConPollo.jpg',
       22
WHERE NOT EXISTS (SELECT 1 FROM products WHERE name = 'Arroz con Pollo');
