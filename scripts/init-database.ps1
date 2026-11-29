# Optional: creates the schema and loads the default sample data manually (needs the mysql client on PATH).
# Run from the project root. You will be asked for your MySQL password.
mysql -u root -p -e "source database/init-database.sql"
mysql -u root -p -e "source database/verify.sql"
