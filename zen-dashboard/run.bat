@echo off
call compile.bat
if %errorlevel% neq 0 (
    echo Cannot start server because compilation failed.
    pause
    exit /b %errorlevel%
)
echo Starting server on http://localhost:8080...
java -cp out com.zen.App
pause
