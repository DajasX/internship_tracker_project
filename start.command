#!/bin/zsh
# Starts the website: double-click this file in Finder (macOS).
# To stop the site, press Ctrl+C in the window that opens.

cd "${0:A:h}" || exit 1   # the folder this file is in (a link to it works too)

if [[ ! -f pom.xml ]]; then
    echo "The project is not in this folder: $PWD"
    echo "Keep start.command in the project folder and make a link to it instead of moving it."
    exit 1
fi

JAR=target/internship-tracker.jar
SITE=http://localhost:8080

# Which database to open: the practice one if it exists, otherwise the usual one
DATABASE=tracker.db
[[ -f sql-practice/practice.db ]] && DATABASE=sql-practice/practice.db

# Already running? Then only open the browser
if curl -s -o /dev/null -m 2 $SITE; then
    echo "The site is already running: $SITE"
    open $SITE
    exit
fi

# Build again only if the code has changed since the last build
if [[ ! -f $JAR || -n $(find src pom.xml -newer $JAR -print -quit) ]]; then
    echo "Building the project, please wait..."
    mvn -q clean package -DskipTests || { echo "The build failed, see the errors above."; exit 1 }
    touch $JAR
fi

# Open the browser as soon as the site answers
(for i in {1..60}; do curl -s -o /dev/null -m 1 $SITE && open $SITE && break; sleep 0.5; done) &

echo "Database: $DATABASE. To stop the site, press Ctrl+C."
java -jar $JAR --web $DATABASE
