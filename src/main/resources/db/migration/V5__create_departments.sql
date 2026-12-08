-- The hospital's departments. The doctor finder groups doctors by these, and
-- doctors.specialization holds the department's name.
-- keywords are the everyday words patients use, so "skin" finds Dermatology.
CREATE TABLE departments (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name         VARCHAR(100) NOT NULL UNIQUE,
    description  VARCHAR(255) NOT NULL,
    keywords     VARCHAR(255) NOT NULL,
    sort_order   INT          NOT NULL
);

INSERT INTO departments (name, description, keywords, sort_order) VALUES
    ('General Medicine', 'Fever, infections, check-ups and everyday health problems',      'general, physician, fever, cold, cough, check-up, family doctor', 1),
    ('Pediatrics',       'Care for babies, children and teenagers',                         'child, children, baby, kids, infant, paediatrics',               2),
    ('Dermatology',      'Skin, hair and nail problems',                                     'skin, hair, nails, rash, acne, allergy',                         3),
    ('Dentistry',        'Teeth, gums and mouth care',                                       'dental, dentist, teeth, tooth, gums, mouth',                     4),
    ('ENT',              'Ear, nose and throat',                                             'ear, nose, throat, sinus, hearing, tonsils',                     5),
    ('Cardiology',       'Heart and blood pressure',                                         'heart, blood pressure, chest pain, cardiac',                      6),
    ('Orthopedics',      'Bones, joints and muscles',                                        'bone, bones, joint, knee, back, fracture, sports injury',        7),
    ('Gynecology',       'Women''s health and pregnancy care',                               'women, pregnancy, gynaecology, periods, obstetrics',              8),
    ('Ophthalmology',    'Eyes and vision',                                                  'eye, eyes, vision, glasses, sight',                               9),
    ('Neurology',        'Brain, nerves and headaches',                                      'brain, nerves, headache, migraine, seizure',                     10),
    ('Psychiatry',       'Mental health and emotional wellbeing',                            'mental health, anxiety, depression, stress, sleep',              11);
