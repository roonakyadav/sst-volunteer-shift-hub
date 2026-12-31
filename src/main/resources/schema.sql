CREATE UNIQUE INDEX IF NOT EXISTS ux_organizer_profiles_lower_email
    ON organizer_profiles (lower(email));
