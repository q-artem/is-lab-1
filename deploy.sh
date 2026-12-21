#!/usr/bin/sh

nice -n 19 ./gradlew clean war
scp -P 2222 build/libs/lab3.war s467205@helios.cs.ifmo.ru:~/lab3.war
ssh -p 2222 s467205@helios.cs.ifmo.ru '~/glassfish7/bin/asadmin --port 24248 deploy --name lab3 --contextroot /lab3 --force=true ~/lab3.war'
echo done
