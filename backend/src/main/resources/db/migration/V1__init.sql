CREATE TABLE users (
  id              BIGSERIAL PRIMARY KEY,
  username        VARCHAR(50)  NOT NULL UNIQUE,
  password_hash   VARCHAR(100) NOT NULL,
  role            VARCHAR(10)  NOT NULL CHECK (role IN ('ADMIN','WORKER')),
  full_name       VARCHAR(100) NOT NULL,
  phone           VARCHAR(20),
  color           VARCHAR(7)   NOT NULL DEFAULT '#3B82F6',
  active          BOOLEAN      NOT NULL DEFAULT TRUE,
  failed_attempts INT          NOT NULL DEFAULT 0,
  locked_until    TIMESTAMPTZ,
  created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE zones (
  id           BIGSERIAL PRIMARY KEY,
  name         VARCHAR(80) NOT NULL,
  description  TEXT,
  difficulty   SMALLINT    NOT NULL DEFAULT 2 CHECK (difficulty BETWEEN 1 AND 3),
  days_of_week JSONB       NOT NULL DEFAULT '[1,2,3,4,5,6]',
  active       BOOLEAN     NOT NULL DEFAULT TRUE,
  sort_order   INT         NOT NULL DEFAULT 0,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE zone_checklist_items (
  id       BIGSERIAL PRIMARY KEY,
  zone_id  BIGINT NOT NULL REFERENCES zones(id) ON DELETE CASCADE,
  text     VARCHAR(150) NOT NULL,
  position INT NOT NULL DEFAULT 0
);

CREATE TABLE assignments (
  id             BIGSERIAL PRIMARY KEY,
  date           DATE        NOT NULL,
  zone_id        BIGINT      NOT NULL REFERENCES zones(id),
  worker_id      BIGINT      REFERENCES users(id),
  position       INT         NOT NULL DEFAULT 0,
  status         VARCHAR(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','DONE','SKIPPED')),
  done_at        TIMESTAMPTZ,
  note           VARCHAR(300),
  photo_url      VARCHAR(500),
  checklist_done JSONB       NOT NULL DEFAULT '[]',
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (date, zone_id)
);
CREATE INDEX idx_assignments_date        ON assignments(date);
CREATE INDEX idx_assignments_worker_date ON assignments(worker_id, date);

CREATE TABLE absences (
  id        BIGSERIAL PRIMARY KEY,
  worker_id BIGINT NOT NULL REFERENCES users(id),
  date      DATE   NOT NULL,
  reason    VARCHAR(150),
  UNIQUE (worker_id, date)
);
