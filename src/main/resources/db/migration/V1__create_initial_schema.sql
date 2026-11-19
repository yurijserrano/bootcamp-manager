
-- Bootcamp Manager - Initial Database Schema

CREATE TABLE bootcamps (
    id INTEGER PRIMARY KEY CHECK (id > 0),
    name TEXT NOT NULL CHECK (length(trim(name)) > 0),
    description TEXT NOT NULL CHECK (length(trim(description)) > 0),
    start_date TEXT NOT NULL,
    end_date TEXT NOT NULL,
    contents_locked INTEGER NOT NULL DEFAULT 0
        CHECK (contents_locked IN (0, 1)),
    CHECK (end_date >= start_date)
);

CREATE TABLE developers (
    id INTEGER PRIMARY KEY CHECK (id > 0),
    name TEXT NOT NULL CHECK (length(trim(name)) > 0),
    email TEXT NOT NULL CHECK (length(trim(email)) > 0)
);


CREATE TABLE contents (
    bootcamp_id INTEGER NOT NULL,
    id INTEGER NOT NULL CHECK (id > 0),
    position INTEGER NOT NULL CHECK (position >= 0),
    kind TEXT NOT NULL
        CHECK (kind IN ('COURSE', 'MENTORSHIP')),
    title TEXT NOT NULL CHECK (length(trim(title)) > 0),
    description TEXT NOT NULL
        CHECK (length(trim(description)) > 0),
    duration_hours INTEGER,
    mentorship_date TEXT,

    PRIMARY KEY (bootcamp_id, id),
    UNIQUE (bootcamp_id, position),

    FOREIGN KEY (bootcamp_id)
        REFERENCES bootcamps(id),

    CHECK (
        (
            kind = 'COURSE'
            AND duration_hours IS NOT NULL
            AND duration_hours > 0
            AND mentorship_date IS NULL
        )
        OR
        (
            kind = 'MENTORSHIP'
            AND duration_hours IS NULL
            AND mentorship_date IS NOT NULL
        )
    )
);

CREATE TABLE enrollments (
    id INTEGER PRIMARY KEY CHECK (id > 0),
    developer_id INTEGER NOT NULL,
    bootcamp_id INTEGER NOT NULL,

    UNIQUE (developer_id, bootcamp_id),
    UNIQUE (id, bootcamp_id),

    FOREIGN KEY (developer_id)
        REFERENCES developers(id),

    FOREIGN KEY (bootcamp_id)
        REFERENCES bootcamps(id)
);

CREATE TABLE completed_contents (
    enrollment_id INTEGER NOT NULL,
    bootcamp_id INTEGER NOT NULL,
    content_id INTEGER NOT NULL,

    PRIMARY KEY (enrollment_id, content_id),

    FOREIGN KEY (enrollment_id, bootcamp_id)
        REFERENCES enrollments(id, bootcamp_id),

    FOREIGN KEY (bootcamp_id, content_id)
        REFERENCES contents(bootcamp_id, id)
);

-- Prevent enrollment in an empty bootcamp.

CREATE TRIGGER prevent_empty_bootcamp_enrollment
BEFORE INSERT ON enrollments
FOR EACH ROW
WHEN NOT EXISTS (
    SELECT 1
    FROM contents
    WHERE bootcamp_id = NEW.bootcamp_id
)
BEGIN
    SELECT RAISE(
        ABORT, 'Cannot enroll in a bootcamp without contents'
    );
END;

-- Lock the catalog when the first enrollment is registered.

CREATE TRIGGER lock_catalog_after_enrollment
AFTER INSERT ON enrollments
FOR EACH ROW
BEGIN
    UPDATE bootcamps
    SET contents_locked = 1
    WHERE id = NEW.bootcamp_id;
END;

-- Prevent adding content after the catalog is locked.

CREATE TRIGGER prevent_content_addition_when_locked
BEFORE INSERT ON contents
FOR EACH ROW
WHEN EXISTS (
    SELECT 1 FROM bootcamps
    WHERE id = NEW.bootcamp_id
      AND contents_locked = 1
)
BEGIN
    SELECT RAISE(
        ABORT, 'Cannot add content to a locked bootcamp'
    );
END;

-- Prevent changing content in a locked catalog.

CREATE TRIGGER prevent_content_update_when_locked
BEFORE UPDATE ON contents
FOR EACH ROW
WHEN EXISTS (
    SELECT 1 FROM bootcamps
    WHERE id = OLD.bootcamp_id AND contents_locked = 1
)
OR EXISTS (
    SELECT 1 FROM bootcamps
    WHERE id = NEW.bootcamp_id AND contents_locked = 1
)
BEGIN
    SELECT RAISE(
        ABORT, 'Cannot update content in a locked bootcamp'
    );
END;

-- Prevent deleting content from a locked catalog.

CREATE TRIGGER prevent_content_deletion_when_locked
BEFORE DELETE ON contents
FOR EACH ROW
WHEN EXISTS (
    SELECT 1 FROM bootcamps
    WHERE id = OLD.bootcamp_id
      AND contents_locked = 1
)
BEGIN
    SELECT RAISE(
        ABORT, 'Cannot delete content from a locked bootcamp'
    );
END;

-- A locked catalog cannot be unlocked.

CREATE TRIGGER prevent_catalog_unlock
BEFORE UPDATE OF contents_locked ON bootcamps
FOR EACH ROW
WHEN OLD.contents_locked = 1
     AND NEW.contents_locked = 0
BEGIN
    SELECT RAISE(
        ABORT, 'Bootcamp catalog cannot be unlocked'
    );
END;
