# Display logs

When the display is started from this project (`mvn clean javafx:run` in `qfrds-controller-simulator`), it writes its logs here:

- `cris-YYYY-MM-DD.log`: one file per day. Every byte received from CRIS (hex and text), each complete message, what the display sent back, and every line of the controller window, including each `PARSE ERROR`.
- `serial.log`: serial port details (ports found at startup, connects and disconnects, each received line).
- `startup.log`: only if the app fails to start.

To share a day's log, from the project folder:

```
git add logs
git commit -m "CRIS logs"
git push
```

The logs contain real ticket data and UPI payment strings, so push them only to a private repository.

Nothing limits the size of these files or deletes old ones yet; that needs adding before deployment.
