# Kadapa shawarma sales logbook

A single-owner counter and receipt book. Tap the items, adjust quantities, choose Cash or UPI and tap **Record sale**. The confirmation includes the MySQL sale ID. The counter keeps its draft in the current browser tab across refreshes. If a save is interrupted, **Retry same sale** uses the original reference to recover the receipt.

## 1. Run on localhost from IntelliJ

Install a Java 21 JDK and MySQL Server 8.0 or later. Start MySQL. Open a terminal and enter `mysql -u root -p`, or open a MySQL Workbench SQL tab as your database administrator. Run these statements once. Replace the placeholder inside quotes with a new private database password before running them.

```sql
CREATE DATABASE shawarma_log CHARACTER SET utf8mb4;
CREATE USER 'logbook_app'@'localhost' IDENTIFIED BY '<your new database password>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES ON shawarma_log.*
  TO 'logbook_app'@'localhost';
```

1. In IntelliJ choose **File → Open**, select the project folder containing `pom.xml`, and load it as a Maven project. In **Project Structure → Project SDK**, choose JDK 21. Allow Maven to download dependencies.
2. Open `src/main/java/in/kadapa/logbook/LogbookApplication.java`. Use the gutter arrow beside `main` to create an Application run configuration. Under **Run → Edit Configurations**, select it and open **Environment variables** (under **Modify options** if hidden). Add the variables below as separate rows.
3. Run **LogbookApplication** and open [localhost:8080](http://localhost:8080). Sign in with the owner credentials. Spring initializes tables and two sample items on first startup. Later starts preserve menu edits and sales.

| Variable | Local value |
| --- | --- |
| `OWNER_USERNAME` | A login name you choose |
| `OWNER_PASSWORD` | A strong private owner password, up to 72 UTF-8 bytes |
| `DB_USER` | `logbook_app` |
| `DB_PASSWORD` | The password you chose in the SQL statement |
| `DB_HOST` | Optional, defaults to `localhost` |
| `DB_PORT` | Optional, defaults to `3306` |
| `DB_NAME` | Optional, defaults to `shawarma_log` |
| `PORT` | Optional, defaults to `8080` |
| `COOKIE_SECURE` | Defaults to `false` for local HTTP. Set to `true` on Railway. |

The app builds its single Spring Security user from the two owner variables at each start and hashes the password with BCrypt. To rotate the login, change the variables and restart. Keep the IntelliJ run configuration private. The owner only needs their browser login.

For command-line use, set the same environment variables in your shell and run `mvn spring-boot:run` from the project folder. To build an executable JAR, use `mvn clean package`, then `java -jar target/logbook-1.0.0.jar`.

## 2. Deploy on Railway with persistent MySQL and HTTPS

1. Push the project source to a GitHub repository. Keep the supplied Dockerfile and pom.xml together at its root. Leave passwords and local IntelliJ settings out of Git.
2. Create a Railway project. Choose **New → Database → MySQL**. In the MySQL service, verify the persistent volume is mounted at `/var/lib/mysql`. Keep this service and volume when redeploying your app.
3. In the same project and environment, choose **New → GitHub Repo** and select your repository. Railway builds the Dockerfile with Maven and Java 21. If an initial deployment starts before variables are set, complete the next step and redeploy.
4. In the **app service → Variables**, enter the values below. The references assume your database service is named `MySQL`. Use the variable reference picker if its name differs.

| App variable | Railway value |
| --- | --- |
| `DB_HOST` | `${{MySQL.MYSQLHOST}}` |
| `DB_PORT` | `${{MySQL.MYSQLPORT}}` |
| `DB_NAME` | `${{MySQL.MYSQLDATABASE}}` |
| `DB_USER` | `${{MySQL.MYSQLUSER}}` |
| `DB_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `OWNER_USERNAME` | Your chosen owner login |
| `OWNER_PASSWORD` | A new private owner password |
| `COOKIE_SECURE` | `true` |
| `PORT` | `8080` |

5. Apply the changes and deploy. Once logs show the application has started, open the **app service → Settings → Networking → Public Networking → Generate Domain**. Select target port `8080` if prompted. Open the generated HTTPS link on the owner's phone and sign in. The database connection stays on Railway's private network.
6. Bookmark the link. Railway runs the app independently of your laptop while the project is active and funded. Set up database backups in the MySQL service. A new Railway database starts with an empty sales history.

[Railway MySQL guide](https://docs.railway.com/databases/mysql) · [Railway public networking](https://docs.railway.com/networking/public-networking)

## Verify the counter and persistence

Use a fresh test database and finish the check within one shop day.

1. Tap **Chicken Shawarma** twice. Confirm quantity 2 and ₹300. Choose **UPI**, tap **Record sale**, and note the receipt ID. Refresh.
2. Tap **Chicken Shawarma** once, choose **Cash**, and record the sale. Note the second ID.
3. Open **Reports → Today**. Expect **2 sales, ₹450 total, ₹150 cash and ₹300 UPI**. The first receipt should have one line with quantity 2.
4. Stop the Java application, leave MySQL running, then start it again with the same variables. Log in and check Today. Both IDs and totals should match. On Railway, redeploy just the app and repeat this check.
5. In Menu, change Chicken Shawarma to ₹160. Verify the two older receipts still show ₹150 each. Void the cash sale using **Void sale → Confirm void**. Both receipts remain visible, the cash receipt says **Voided**, and totals become **1 sale, ₹300 total, ₹0 cash, ₹300 UPI**.

## Where to read the code

Start with `ShopController.java` for routes and period totals, then `CheckoutService.java` for validation and the sale transaction. MySQL enforces one receipt per checkout token. Each sale line stores the charged name, price and quantity. Report dates use Asia/Kolkata with Monday as the first day of the week. Templates, counter JavaScript, CSS, and the startup SQL are under `src/main/resources`.
