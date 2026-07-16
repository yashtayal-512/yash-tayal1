@echo off
echo Compiling Zen Dashboard Java backend...
if not exist out mkdir out
javac -d out backend\src\com\zen\App.java backend\src\com\zen\handlers\StaticFileHandler.java backend\src\com\zen\handlers\TaskHandler.java backend\src\com\zen\handlers\NotesHandler.java
if %errorlevel% neq 0 (
    echo Compilation FAILED!
    exit /b %errorlevel%
)
echo Compilation successful.
