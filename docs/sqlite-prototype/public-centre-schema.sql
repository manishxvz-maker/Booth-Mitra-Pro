CREATE TABLE centre_catalogue (
  state TEXT NOT NULL,
  election TEXT NOT NULL,
  lok_sabha TEXT NOT NULL,
  vidhan_sabha TEXT NOT NULL,
  sector TEXT NOT NULL,
  part INTEGER NOT NULL CHECK(part > 0),
  centre TEXT NOT NULL,
  PRIMARY KEY(state, election, lok_sabha, vidhan_sabha, sector, part)
);
