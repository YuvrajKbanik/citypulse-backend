@echo off
echo ============================================
echo  CityPulse - PostGIS Installer
echo  Run this script as Administrator
echo ============================================
echo.

set SRC=%TEMP%\postgis_extracted\postgis-bundle-pg17-3.6.2x64
set PG=C:\Program Files\PostgreSQL\17

echo Copying PostGIS bin files...
xcopy /E /Y /Q "%SRC%\bin" "%PG%\bin\"
if errorlevel 1 (
    echo ERROR: Failed to copy bin files. Are you running as Administrator?
    pause
    exit /b 1
)

echo Copying PostGIS lib files...
xcopy /E /Y /Q "%SRC%\lib" "%PG%\lib\"

echo Copying PostGIS extension files...
xcopy /E /Y /Q "%SRC%\share\extension" "%PG%\share\extension\"

echo Copying PostGIS contrib files...
xcopy /E /Y /Q "%SRC%\share\contrib" "%PG%\share\contrib\"

echo.
echo ============================================
echo  PostGIS files copied successfully!
echo  Now creating the PostGIS extension...
echo ============================================

set PGPASSWORD=postgres
"%PG%\bin\psql.exe" -h 127.0.0.1 -U postgres -d citypulse -p 5432 -c "CREATE EXTENSION IF NOT EXISTS postgis;"
"%PG%\bin\psql.exe" -h 127.0.0.1 -U postgres -d citypulse -p 5432 -c "CREATE EXTENSION IF NOT EXISTS pgcrypto;"
"%PG%\bin\psql.exe" -h 127.0.0.1 -U postgres -d citypulse -p 5432 -c "GRANT ALL ON ALL TABLES IN SCHEMA public TO citypulse;"
"%PG%\bin\psql.exe" -h 127.0.0.1 -U postgres -d citypulse -p 5432 -c "SELECT extname, extversion FROM pg_extension;"

echo.
echo ============================================
echo  Done! You can now close this window and
echo  run: mvn spring-boot:run
echo ============================================
pause
