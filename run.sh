#!/bin/bash

# Simple script to compile and run the Spending Tracker application

echo "Compiling the project..."
javac -cp "lib/*:src" -d out $(find src -name "*.java")

if [ $? -eq 0 ]; then
    echo "Compilation successful. Running the application..."
    java -cp "lib/*:out" gui.SpendingTracker
else
    echo "Compilation failed. Please check for errors."
fi
