#!/bin/bash
# Runs once, on the first start of an empty MySQL volume.
# Creates one database per service and gives the app user access to all of them.
set -euo pipefail
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS bidvelocity_auth;
CREATE DATABASE IF NOT EXISTS bidvelocity_auction;
CREATE DATABASE IF NOT EXISTS bidvelocity_bidding;
CREATE DATABASE IF NOT EXISTS bidvelocity_payment;
GRANT ALL PRIVILEGES ON bidvelocity_auth.*    TO '$MYSQL_USER'@'%';
GRANT ALL PRIVILEGES ON bidvelocity_auction.* TO '$MYSQL_USER'@'%';
GRANT ALL PRIVILEGES ON bidvelocity_bidding.* TO '$MYSQL_USER'@'%';
GRANT ALL PRIVILEGES ON bidvelocity_payment.* TO '$MYSQL_USER'@'%';
FLUSH PRIVILEGES;
SQL
