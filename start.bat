@echo off
echo ========================================
echo Log Analysis System - Start
echo ========================================
echo.

echo [Step 1] Generating test data...
cd data-generator
python generator.py
cd ..

echo.
echo [Step 2] Starting Flask analysis service...
start cmd /k "cd analysis && python app.py"

timeout /t 3 /nobreak >nul

echo.
echo [Step 3] Starting Spring Boot backend...
start cmd /k "cd backend && mvn spring-boot:run"

timeout /t 5 /nobreak >nul

echo.
echo [Step 4] Starting Vue frontend...
start cmd /k "cd frontend && npm run dev"

echo.
echo ========================================
echo System started!
echo Frontend: http://localhost:3000
echo Backend API: http://localhost:8080/api
echo Analysis: http://localhost:5000
echo ========================================
pause
