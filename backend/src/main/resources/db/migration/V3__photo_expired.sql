-- La limpieza automática borra fotos viejas; la tarjeta recuerda que tuvo una para poder explicarlo.
ALTER TABLE assignments ADD COLUMN photo_expired BOOLEAN NOT NULL DEFAULT FALSE;
