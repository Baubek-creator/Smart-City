UPDATE fleet.vehicles v
SET plate_number = left(v.plate_number, 8) || '17'
WHERE v.plate_number IN ('750 AZH 01','750 AZI 01','750 BZK 01','750 BZL 01','750 CZM 01','750 CZN 01','750 DZP 01')
AND NOT EXISTS (SELECT 1 FROM fleet.vehicles other WHERE other.plate_number = left(v.plate_number, 8) || '17');
