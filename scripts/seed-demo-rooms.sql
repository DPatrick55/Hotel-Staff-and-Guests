-- Hotel Staff and Guests - Demo rooms
-- Run only against an initialized demo database.
-- Adjust IDs for another installation.

SET @hotel_id = 1;
SET @room_type_id = 1;

START TRANSACTION;

INSERT INTO rooms (
    hotel_id, room_type_id, number, floor,
    operational_status, cleaning_status, version
)
WITH RECURSIVE
floors AS (
    SELECT 1 AS floor_no
    UNION ALL
    SELECT floor_no + 1 FROM floors WHERE floor_no < 5
),
numbers AS (
    SELECT 1 AS room_no
    UNION ALL
    SELECT room_no + 1 FROM numbers WHERE room_no < 20
)
SELECT
    @hotel_id,
    @room_type_id,
    CAST(f.floor_no * 100 + n.room_no AS CHAR),
    f.floor_no,
    'ACTIVE',
    'CLEAN',
    0
FROM floors f
CROSS JOIN numbers n
JOIN room_types rt
    ON rt.id = @room_type_id
    AND rt.hotel_id = @hotel_id
WHERE NOT EXISTS (
    SELECT 1
    FROM rooms r
    WHERE r.hotel_id = @hotel_id
      AND r.number = CAST(
          f.floor_no * 100 + n.room_no AS CHAR
      )
);

SELECT ROW_COUNT() AS inserted_rooms;

COMMIT;

SELECT floor, COUNT(*) AS room_count
FROM rooms
WHERE hotel_id = @hotel_id
GROUP BY floor
ORDER BY floor;

SELECT COUNT(*) AS total_rooms
FROM rooms
WHERE hotel_id = @hotel_id;