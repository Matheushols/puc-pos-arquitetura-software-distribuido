#!/bin/sh
# The tables of stations and bicycles must exist before the first scheduled run.
set -eu
dbt seed
exec supercronic -passthrough-logs "${AGENDA:-/etc/pedal/crontab}"
