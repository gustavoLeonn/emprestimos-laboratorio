package io.github.gustavoleonn.lab;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
class DemoData implements ApplicationRunner {
    private final LabService lab;

    DemoData(LabService lab) {
        this.lab = lab;
    }

    @Override
    public void run(ApplicationArguments args) {
        lab.registerEquipment("KIT-04", "Kit Arduino Uno");
        lab.registerEquipment("MED-12", "Multímetro digital");
        var scope = lab.registerEquipment("OSC-08", "Osciloscópio");
        var power = lab.registerEquipment("FNT-03", "Fonte de bancada");

        lab.lend(scope.id(), "Equipe Atlas");
        var previousLoan = lab.lend(power.id(), "Equipe Nuvem");
        lab.registerReturn(previousLoan.id());
    }
}
