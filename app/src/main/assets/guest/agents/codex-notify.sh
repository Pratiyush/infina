#!/bin/bash
# Codex adds the turn's details as an argument, including message text. Leave that out of the alert.
exec /opt/infina/bin/infina notify "Codex is waiting for you"
