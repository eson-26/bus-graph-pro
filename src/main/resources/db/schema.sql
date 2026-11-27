-- 站名用 utf8mb4_bin：数据里同时存在「巨龙大道F阳光城站」和「巨龙大道f阳光城站」，
-- 大小写不敏感的排序规则会把它们并成一个站（923 变 922）。
CREATE TABLE IF NOT EXISTS route (
  id            VARCHAR(32)  PRIMARY KEY,
  no            VARCHAR(32)  COLLATE utf8mb4_bin NOT NULL,
  start_station VARCHAR(128) COLLATE utf8mb4_bin NOT NULL,
  end_station   VARCHAR(128) COLLATE utf8mb4_bin NOT NULL,
  station_count INT          NOT NULL,
  KEY idx_route_no (no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS route_station (
  route_id     VARCHAR(32)  NOT NULL,
  seq          INT          NOT NULL,
  station_name VARCHAR(128) COLLATE utf8mb4_bin NOT NULL,
  PRIMARY KEY (route_id, seq),
  KEY idx_station (station_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS import_log (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  source_file   VARCHAR(255) NOT NULL,
  imported_at   DATETIME     NOT NULL,
  route_count   INT          NOT NULL,
  station_count INT          NOT NULL,
  warnings      JSON         NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS app_meta (
  meta_key   VARCHAR(64)  PRIMARY KEY,
  meta_value VARCHAR(512) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO app_meta(meta_key, meta_value) VALUES ('graph_version', '0');
