package app.hudlessons;

/**
 * The lesson titles of the textbooks, as read from Kerboodle's contents pages on 13 November 2026 (the same lists the planner uses):
 * Activate 1, 2 and 3, the three AQA GCSE Combined Science: Trilogy books and OCR A Level Chemistry.
 * A line starting # is a book (name|words that help a YouTube search), = is a chapter, anything else is a lesson.
 */
final class LessonList {
    private LessonList() {
    }

    static final String DATA =
            "#KS3 Activate 1 (Year 7)|KS3 science\n" +
            "=Chapter 1 Working scientifically\n" +
            "1.1 Asking scientific questions\n" +
            "1.2 Planning investigations\n" +
            "1.3 Recording data\n" +
            "1.4 Analysing data\n" +
            "1.5 Evaluating data\n" +
            "=B1, Chapter 1: Cells\n" +
            "B1 1.1 Observing cells\n" +
            "B1 1.2 Plant and animal cells\n" +
            "B1 1.3 Specialised cells\n" +
            "B1 1.4 Movement of substances\n" +
            "B1 1.5 Unicellular organisms\n" +
            "=B1, Chapter 2: Structure and function of body systems\n" +
            "B1 2.1 Levels of organisation\n" +
            "B1 2.2 Gas exchange\n" +
            "B1 2.3 Breathing\n" +
            "B1 2.4 Skeleton\n" +
            "B1 2.5 Movement: joints\n" +
            "B1 2.6 Movement: muscles\n" +
            "=B1, Chapter 3: Reproduction\n" +
            "B1 3.1 Adolescence\n" +
            "B1 3.2 Reproductive systems\n" +
            "B1 3.3 Fertilisation and implantation\n" +
            "B1 3.4 Development of a fetus\n" +
            "B1 3.5 The menstrual cycle\n" +
            "B1 3.6 Flowers and pollination\n" +
            "B1 3.7 Fertilisation and germination\n" +
            "B1 3.8 Seed dispersal\n" +
            "=C1, Chapter 1: Particles and their behaviour\n" +
            "C1 1.1 The particle model\n" +
            "C1 1.2 States of matter\n" +
            "C1 1.3 Melting and freezing\n" +
            "C1 1.4 Boiling\n" +
            "C1 1.5 More changes of state\n" +
            "C1 1.6 Diffusion\n" +
            "C1 1.7 Gas pressure\n" +
            "=C1, Chapter 2: Elements, atoms, and compounds\n" +
            "C1 2.1 Elements\n" +
            "C1 2.2 Atoms\n" +
            "C1 2.3 Compounds\n" +
            "C1 2.4 Chemical formulae\n" +
            "=C1, Chapter 3: Reactions\n" +
            "C1 3.1 Chemical reactions\n" +
            "C1 3.2 Word equations\n" +
            "C1 3.3 Burning fuels\n" +
            "C1 3.4 Thermal decomposition\n" +
            "C1 3.5 Conservation of mass\n" +
            "C1 3.6 Exothermic and endothermic\n" +
            "=C1, Chapter 4: Acids and alkalis\n" +
            "C1 4.1 Acids and alkalis\n" +
            "C1 4.2 Indicators and pH\n" +
            "C1 4.3 Neutralisation\n" +
            "C1 4.4 Making salts\n" +
            "=P1, Chapter 1: Forces\n" +
            "P1 1.1 Introduction to forces\n" +
            "P1 1.2 Squashing and stretching\n" +
            "P1 1.3 Drag forces and friction\n" +
            "P1 1.4 Forces at a distance\n" +
            "P1 1.5 Balanced and unbalanced\n" +
            "=P1, Chapter 2: Sound\n" +
            "P1 2.1 Waves\n" +
            "P1 2.2 Sound and energy transfer\n" +
            "P1 2.3 Loudness and pitch\n" +
            "P1 2.4 Detecting sound\n" +
            "P1 2.5 Echoes and ultrasound\n" +
            "=P1, Chapter 3: Light\n" +
            "P1 3.1 Light\n" +
            "P1 3.2 Reflection\n" +
            "P1 3.3 Refraction\n" +
            "P1 3.4 The eye and the camera\n" +
            "P1 3.5 Colour\n" +
            "=P1, Chapter 4: Space\n" +
            "P1 4.1 The night sky\n" +
            "P1 4.2 The Solar System\n" +
            "P1 4.3 The Earth\n" +
            "P1 4.4 The Moon\n" +
            "#KS3 Activate 2 (Year 8)|KS3 science\n" +
            "=B2, Chapter 1: Health and lifestyle\n" +
            "B2 1.1 Nutrients\n" +
            "B2 1.2 Food tests\n" +
            "B2 1.3 Unhealthy diet\n" +
            "B2 1.4 Digestive system\n" +
            "B2 1.5 Bacteria and enzymes in digestion\n" +
            "B2 1.6 Drugs\n" +
            "B2 1.7 Alcohol\n" +
            "B2 1.8 Smoking\n" +
            "=B2, Chapter 2: Ecosystem processes\n" +
            "B2 2.1 Photosynthesis\n" +
            "B2 2.2 Leaves\n" +
            "B2 2.3 Plant minerals\n" +
            "B2 2.4 Chemosynthesis\n" +
            "B2 2.5 Aerobic respiration\n" +
            "B2 2.6 Anaerobic respiration\n" +
            "B2 2.7 Food chains and webs\n" +
            "B2 2.8 Disruption to food chains and webs\n" +
            "B2 2.9 Ecosystems\n" +
            "=B2, Chapter 3: Adaptation and inheritance\n" +
            "B2 3.1 Competition and adaptation\n" +
            "B2 3.2 Adapting to change\n" +
            "B2 3.3 Variation\n" +
            "B2 3.4 Continuous and discontinuous\n" +
            "B2 3.5 Inheritance\n" +
            "B2 3.6 Natural selection\n" +
            "B2 3.7 Extinction\n" +
            "=C2, Chapter 1: The Periodic Table\n" +
            "C2 1.1 Metals and non-metals\n" +
            "C2 1.2 Groups and periods\n" +
            "C2 1.3 The elements of Group 1\n" +
            "C2 1.4 The elements of Group 7\n" +
            "C2 1.5 The elements of Group 0\n" +
            "=C2, Chapter 2: Separation techniques\n" +
            "C2 2.1 Mixtures\n" +
            "C2 2.2 Solutions\n" +
            "C2 2.3 Solubility\n" +
            "C2 2.4 Filtration\n" +
            "C2 2.5 Evaporation and distillation\n" +
            "C2 2.6 Chromatography\n" +
            "=C2, Chapter 3: Metals and acids\n" +
            "C2 3.1 Acids and metals\n" +
            "C2 3.2 Metals and oxygen\n" +
            "C2 3.3 Metals and water\n" +
            "C2 3.4 Metal displacement reactions\n" +
            "C2 3.5 Extracting metals\n" +
            "C2 3.6 Ceramics\n" +
            "C2 3.7 Polymers\n" +
            "C2 3.8 Composites\n" +
            "=C2, Chapter 4: The Earth\n" +
            "C2 4.1 The Earth and its atmosphere\n" +
            "C2 4.2 Sedimentary rocks\n" +
            "C2 4.3 Igneous and metamorphic rocks\n" +
            "C2 4.4 The rock cycle\n" +
            "C2 4.5 The carbon cycle\n" +
            "C2 4.6 Climate change\n" +
            "C2 4.7 Recycling\n" +
            "=P2, Chapter 1: Electricity and magnetism\n" +
            "P2 1.1 Charging up\n" +
            "P2 1.2 Circuits and current\n" +
            "P2 1.3 Potential difference\n" +
            "P2 1.4 Series and parallel\n" +
            "P2 1.5 Resistance\n" +
            "P2 1.6 Magnets and magnetic fields\n" +
            "P2 1.7 Electromagnets\n" +
            "P2 1.8 Using electromagnets\n" +
            "=P2, Chapter 2: Energy\n" +
            "P2 2.1 Food and fuels\n" +
            "P2 2.2 Energy adds up\n" +
            "P2 2.3 Energy and temperature\n" +
            "P2 2.4 Energy transfer: particles\n" +
            "P2 2.5 Energy transfer: radiation\n" +
            "P2 2.6 Energy resources\n" +
            "P2 2.7 Energy and power\n" +
            "P2 2.8 Work, energy, and machines\n" +
            "=P2, Chapter 3: Motion and pressure\n" +
            "P2 3.1 Speed\n" +
            "P2 3.2 Motion graphs\n" +
            "P2 3.3 Pressure in gases\n" +
            "P2 3.4 Pressure in liquids\n" +
            "P2 3.5 Pressure on solids\n" +
            "P2 3.6 Turning forces\n" +
            "#KS3 Activate 3 (Year 9)|KS3 science\n" +
            "=B3, Chapter 1: New technology\n" +
            "B3 1.1 Genetics\n" +
            "B3 1.2 Inherited disorders\n" +
            "B3 1.3 Selective breeding\n" +
            "B3 1.4 Genetic engineering\n" +
            "B3 1.5 Cloning\n" +
            "B3 1.6 Biotechnology 1\n" +
            "B3 1.7 Biotechnology 2\n" +
            "B3 1.8 Enzymes in industry\n" +
            "=B3, Chapter 2: Turning points in biology\n" +
            "B3 2.1 Vaccines 1\n" +
            "B3 2.2 Vaccines 2\n" +
            "B3 2.3 Antibiotics 1\n" +
            "B3 2.4 Antibiotics 2\n" +
            "B3 2.5 DNA\n" +
            "B3 2.6 Charles Darwin\n" +
            "B3 2.7 Preventing extinction\n" +
            "=B3, Chapter 3: Detection\n" +
            "B3 3.1 Microscopy\n" +
            "B3 3.2 Fingerprinting\n" +
            "B3 3.3 DNA fingerprinting\n" +
            "B3 3.4 Blood typing\n" +
            "B3 3.5 Time of death\n" +
            "B3 3.6 Pathology\n" +
            "=C3, Chapter 1: New technology\n" +
            "C3 1.1 Nanoparticles\n" +
            "C3 1.2 Using nanoparticles\n" +
            "C3 1.3 Nanoparticles in medicine\n" +
            "C3 1.4 Nanoparticle safety\n" +
            "C3 1.5 Cars: pros and cons\n" +
            "C3 1.6 New fuels\n" +
            "C3 1.7 Cleaning up exhausts\n" +
            "C3 1.8 Hybrid electric cars\n" +
            "=C3, Chapter 2: Turning points in chemistry\n" +
            "C3 2.1 Evidence for atoms\n" +
            "C3 2.2 Looking into atoms\n" +
            "C3 2.3 Discovering the Periodic Table\n" +
            "C3 2.4 Lessons from fossils\n" +
            "C3 2.5 The oldest primate\n" +
            "=C3, Chapter 3: Detection\n" +
            "C3 3.1 Break-in!\n" +
            "C3 3.2 Smelly problem\n" +
            "C3 3.3 Message in a bottle\n" +
            "C3 3.4 Blood alcohol\n" +
            "C3 3.5 Body!\n" +
            "C3 3.6 Clues in the carpet\n" +
            "C3 3.7 A week in court\n" +
            "=P3, Chapter 1: New technology\n" +
            "P3 1.1 Your phone\n" +
            "P3 1.2 Your house\n" +
            "P3 1.3 Your hospital – intensive care\n" +
            "P3 1.4 Your hospital – seeing inside\n" +
            "P3 1.5 Your sports\n" +
            "P3 1.6 Your planet\n" +
            "=P3, Chapter 2: Turning points in physics\n" +
            "P3 2.1 Discovering the Universe 1\n" +
            "P3 2.2 Discovering the Universe 2\n" +
            "P3 2.3 The Big Bang\n" +
            "P3 2.4 Spacecraft and satellites\n" +
            "P3 2.5 Mission to the Moon\n" +
            "P3 2.6 Radioactivity 1\n" +
            "P3 2.7 Radioactivity 2\n" +
            "P3 2.8 Electromagnetism 1\n" +
            "P3 2.9 Electromagnetism 2\n" +
            "=P3, Chapter 3: Detection\n" +
            "P3 3.1 Detecting planets\n" +
            "P3 3.2 Detecting alien life\n" +
            "P3 3.3 Detecting position\n" +
            "P3 3.4 Detecting messages\n" +
            "P3 3.5 Detecting particles\n" +
            "#GCSE Combined Science: Biology|GCSE biology AQA\n" +
            "=Chapter B1 Cell structure and transport\n" +
            "B1.1 The world of the microscope\n" +
            "B1.2 Animal and plant cells\n" +
            "B1.3 Eukaryotic and prokaryotic cells\n" +
            "B1.4 Specialisation in animal cells\n" +
            "B1.5 Specialisation in plant cells\n" +
            "B1.6 Diffusion\n" +
            "B1.7 Osmosis\n" +
            "B1.8 Osmosis in plants\n" +
            "B1.9 Active transport\n" +
            "B1.10 Exchanging materials\n" +
            "=Chapter B2 Cell division\n" +
            "B2.1 Cell division\n" +
            "B2.2 Growth and differentiation\n" +
            "B2.3 Stem cells\n" +
            "B2.4 Stem cell dilemmas\n" +
            "=Chapter B3 Organisation and the digestive system\n" +
            "B3.1 Tissues and organs\n" +
            "B3.2 The human digestive system\n" +
            "B3.3 The chemistry of food\n" +
            "B3.4 Catalysts and enzymes\n" +
            "B3.5 Factors affecting enzyme action\n" +
            "B3.6 How the digestive system works\n" +
            "B3.7 Making digestion efficient\n" +
            "=Chapter B4 Organising animals and plants\n" +
            "B4.1 The blood\n" +
            "B4.2 The blood vessels\n" +
            "B4.3 The heart\n" +
            "B4.4 Helping the heart\n" +
            "B4.5 Breathing and gas exchange\n" +
            "B4.6 Tissues and organs in plants\n" +
            "B4.7 Transport systems in plants\n" +
            "B4.8 Evaporation and transpiration\n" +
            "B4.9 Factors affecting transpiration\n" +
            "=Chapter B5 Communicable diseases\n" +
            "B5.1 Health and disease\n" +
            "B5.2 Pathogens and disease\n" +
            "B5.3 Preventing infections\n" +
            "B5.4 Viral diseases\n" +
            "B5.5 Bacterial diseases\n" +
            "B5.6 Diseases caused by fungi and protsits\n" +
            "B5.7 Human defence responses\n" +
            "=Chapter B6 Preventing and treating disease\n" +
            "B6.1 Vaccination\n" +
            "B6.2 Antibiotics and painkillers\n" +
            "B6.3 Discovering drugs\n" +
            "B6.4 Developing drugs\n" +
            "=Chapter B7 Non-communicable diseases\n" +
            "B7.1 Non-communicable diseases\n" +
            "B7.2 Cancer\n" +
            "B7.3 Smoking and the risk of disease\n" +
            "B7.4 Diet, exercise, and disease\n" +
            "B7.5 Alcohol and other carcinogens\n" +
            "=Chapter B8 Photosynthesis\n" +
            "B8.1 Photosynthesis\n" +
            "B8.2 The rate of photosynthesis\n" +
            "B8.3 How plants use glucose\n" +
            "B8.4 Making the most of photosynthesis\n" +
            "=Chapter B9 Respiration\n" +
            "B9.1 Aerobic respiration\n" +
            "B9.2 The response to exercise\n" +
            "B9.3 Anaerobic respiration\n" +
            "B9.4 Metabolism and the liver\n" +
            "=Chapter B10 The human nervous system\n" +
            "B10.1 Principles of homeostasis\n" +
            "B10.2 The structure and function of the human nervous system\n" +
            "B10.3 Reflex actions\n" +
            "=Chapter B11 Hormonal coordination\n" +
            "B11.1 Principles of hormonal control\n" +
            "B11.2 The control of blood glucose levels\n" +
            "B11.3 Treating diabetes\n" +
            "B11.4 The role of negative feedback\n" +
            "B11.5 Human reproduction\n" +
            "B11.6 Hormones and the menstrual cycle\n" +
            "B11.7 The artificial control of fertility\n" +
            "B11.8 Infertility treatments\n" +
            "=Chapter B12 Reproduction\n" +
            "B12.1 Types of reproduction\n" +
            "B12.2 Cell division in sexual reproduction\n" +
            "B12.3 DNA and the genome\n" +
            "B12.4 Inheritance in action\n" +
            "B12.5 More about genetics\n" +
            "B12.6 Inherited disorders\n" +
            "B12.7 Screening for genetic disorders\n" +
            "=Chapter B13 Variation and evolution\n" +
            "B13.1 Variation\n" +
            "B13.2 Evolution by natural selection\n" +
            "B13.3 Selective breeding\n" +
            "B13.4 Genetic engineering\n" +
            "B13.5 Ethics of genetic technologies\n" +
            "=Chapter B14 Genetics and evolution\n" +
            "B14.1 Evidence for evolution\n" +
            "B14.2 Fossils and extinction\n" +
            "B14.3 More about extinction\n" +
            "B14.4 Antibiotic resistant bacteria\n" +
            "B14.5 Classification\n" +
            "B14.6 New systems of classification\n" +
            "=Chapter B15 Adaptations, interdependence, and competition\n" +
            "B15.1 The importance of communities\n" +
            "B15.2 Organisms in their environment\n" +
            "B15.3 Distribution and abundance\n" +
            "B15.4 Competition in animals\n" +
            "B15.5 Competition in plants\n" +
            "B15.6 Adapt and survive\n" +
            "B15.7 Adaptation in animals\n" +
            "B15.8 Adaptation in plants\n" +
            "=Chapter B16 Organising an ecosystem\n" +
            "B16.1 Feeding relationships\n" +
            "B16.2 Materials cycling\n" +
            "B16.3 The carbon cycle\n" +
            "=Chapter B17 Biodiversity and ecosystems\n" +
            "B17.1 The human population explosion\n" +
            "B17.2 Land and water pollution\n" +
            "B17.3 Air pollution\n" +
            "B17.4 Deforestation and peat destruction\n" +
            "B17.5 Global warming\n" +
            "B17.6 Maintaining biodiversity\n" +
            "#GCSE Combined Science: Chemistry|GCSE chemistry AQA\n" +
            "=Chapter C1 Atomic structure\n" +
            "C1.1 Atoms\n" +
            "C1.2 Chemical equations\n" +
            "C1.3 Separating mixtures\n" +
            "C1.4 Fractional distillation and paper chromatography\n" +
            "C1.5 History of the atom\n" +
            "C1.6 Structure of the atom\n" +
            "C1.7 Ions, atoms, and isotopes\n" +
            "C1.8 Electronic structures\n" +
            "=Chapter C2 The periodic table\n" +
            "C2.1 Development of the periodic table\n" +
            "C2.2 Electronic structures and the periodic table\n" +
            "C2.3 Group 1 – the alkali metals\n" +
            "C2.4 Group 7 – the halogens\n" +
            "C2.5 Explaining trends\n" +
            "=Chapter C3 Structure and bonding\n" +
            "C3.1 States of matter\n" +
            "C3.2 Atoms into ions\n" +
            "C3.3 Ionic bonding\n" +
            "C3.4 Giant ionic structures\n" +
            "C3.5 Covalent bonding\n" +
            "C3.6 Structure of simple molecules\n" +
            "C3.7 Giant covalent structures\n" +
            "C3.8 Fullerenes and graphene\n" +
            "C3.9 Bonding in metals\n" +
            "C3.10 Giant metallic structures\n" +
            "=Chapter C4 Chemical calculations\n" +
            "C4.1 Relative masses and moles\n" +
            "C4.2 Equations and calculations\n" +
            "C4.3 From masses to balanced equations\n" +
            "C4.4 Expressing concentrations\n" +
            "=Chapter C5 Chemical changes\n" +
            "C5.1 The reactivity series\n" +
            "C5.2 Displacement reactions\n" +
            "C5.3 Extracting metals\n" +
            "C5.4 Salts from metals\n" +
            "C5.5 Salts from insoluble bases\n" +
            "C5.6 Making more salts\n" +
            "C5.7 Neutralisation and the pH scale\n" +
            "C5.8 Strong and weak acids\n" +
            "=Chapter C6 Electrolysis\n" +
            "C6.1 Introduction to electrolysis\n" +
            "C6.2 Changes at the electrodes\n" +
            "C6.3 The extraction of aluminium\n" +
            "C6.4 Electrolysis of aqueous solutions\n" +
            "=Chapter C7 Energy changes\n" +
            "C7.1 Exothermic and endothermic reactions\n" +
            "C7.2 Using energy transfers from reactions\n" +
            "C7.3 Reaction profiles\n" +
            "C7.4 Bond energy calculations\n" +
            "=Chapter C8 Rates and equilibrium\n" +
            "C8.1 Rate of reaction\n" +
            "C8.2 Collision theory and surface area\n" +
            "C8.3 The effect of temperature\n" +
            "C8.4 The effect of concentration or pressure\n" +
            "C8.5 The effect of catalysts\n" +
            "C8.6 Reversible reactions\n" +
            "C8.7 Energy and reversible reactions\n" +
            "C8.8 Dynamic equilibrium\n" +
            "C8.9 Altering conditions\n" +
            "=Chapter C9 Crude oil and fuels\n" +
            "C9.1 Hydrocarbons\n" +
            "C9.2 Fractional distillation of oil\n" +
            "C9.3 Burning hydrocarbon fuels\n" +
            "C9.4 Cracking hydrocarbons\n" +
            "=Chapter C10 Chemical analysis\n" +
            "C10.1 Pure substances and mixtures\n" +
            "C10.2 Analysing chromatograms\n" +
            "C10.3 Testing for gases\n" +
            "=Chapter C11 The Earth's atmosphere\n" +
            "C11.1 History of our atmosphere\n" +
            "C11.2 Our evolving atmosphere\n" +
            "C11.3 Greenhouse gases\n" +
            "C11.4 Global climate change\n" +
            "C11.5 Atmospheric pollutants\n" +
            "=Chapter C12 The Earth's resources\n" +
            "C12.1 Finite and renewable resources\n" +
            "C12.2 Water safe to drink\n" +
            "C12.3 Treating waste water\n" +
            "C12.4 Extracting metals from ores\n" +
            "C12.5 Life cycle assessments\n" +
            "C12.6 Reduce, reuse, recycle\n" +
            "#GCSE Combined Science: Physics|GCSE physics AQA\n" +
            "=P1 Conservation and dissipation of energy\n" +
            "P1.1 Changes in energy stores\n" +
            "P1.2 Conservation of energy\n" +
            "P1.3 Energy and work\n" +
            "P1.4 Gravitational potential energy stores\n" +
            "P1.5 Kinetic energy and elastic energy stores\n" +
            "P1.6 Energy dissipation\n" +
            "P1.7 Energy and efficiency\n" +
            "P1.8 Electrical appliances\n" +
            "P1.9 Energy and power\n" +
            "=P2 Energy transfer by heating\n" +
            "P2.1 Energy transfer by conduction\n" +
            "P2.2 Specific heat capacity\n" +
            "P2.3 Heating and insulating buildings\n" +
            "=P3 Energy resources\n" +
            "P3.1 Energy demands\n" +
            "P3.2 Energy from wind and water\n" +
            "P3.3 Power from the Sun and the Earth\n" +
            "P3.4 Energy and the environment\n" +
            "P3.5 Big energy issues\n" +
            "=P4 Electric circuits\n" +
            "P4.1 Electrical charges and fields\n" +
            "P4.2 Potential difference and resistance\n" +
            "P4.3 Component characteristics\n" +
            "P4.4 Series circuits\n" +
            "P4.5 Parallel circuits\n" +
            "=P5 Electricity in the home\n" +
            "P5.1 Alternating current\n" +
            "P5.2 Cables and plugs\n" +
            "P5.3 Electrical power and potential difference\n" +
            "P5.4 Electrical currents and energy transfer\n" +
            "P5.5 Appliances and efficiency\n" +
            "=P6 Molecules and matter\n" +
            "P6.1 Density\n" +
            "P6.2 States of matter\n" +
            "P6.3 Changes of state\n" +
            "P6.4 Internal energy\n" +
            "P6.5 Specific latent heat\n" +
            "P6.6 Gas pressure and temperature\n" +
            "=P7 Radioactivity\n" +
            "P7.1 Atoms and radiation\n" +
            "P7.2 The discovery of the nucleus\n" +
            "P7.3 Changes in the nucleus\n" +
            "P7.4 More about alpha, beta, and gamma radiation\n" +
            "P7.5 Activity and half-life\n" +
            "=P8 Forces in balance\n" +
            "P8.1 Vectors and scalars\n" +
            "P8.2 Forces between objects\n" +
            "P8.3 Resultant forces\n" +
            "P8.4 Centre of mass\n" +
            "P8.5 The parallelogram of forces\n" +
            "P8.6 Resolution of forces\n" +
            "=P9 Motion\n" +
            "P9.1 Speed and distance–time graphs\n" +
            "P9.2 Velocity and acceleration\n" +
            "P9.3 More about velocity–time graphs\n" +
            "P9.4 Analysing motion graphs\n" +
            "=P10 Forces and motion\n" +
            "P10.1 Forces and acceleration\n" +
            "P10.2 Weight and terminal velocity\n" +
            "P10.3 Forces and braking\n" +
            "P10.4 Momentum\n" +
            "P10.5 Forces and elasticity\n" +
            "=P11 Wave properties\n" +
            "P11.1 The nature of waves\n" +
            "P11.2 The properties of waves\n" +
            "P11.3 Reflection and refraction\n" +
            "P11.4 More about waves\n" +
            "=P12 Electromagnetic waves\n" +
            "P12.1 The electromagnetic spectrum\n" +
            "P12.2 Light, infrared, microwaves, and radio waves\n" +
            "P12.3 Communications\n" +
            "P12.4 Ultraviolet waves, X-rays, and gamma rays\n" +
            "P12.5 X-rays in medicine\n" +
            "=P13 Electromagnetism\n" +
            "P13.1 Magnetic fields\n" +
            "P13.2 Magnetic fields of electric current\n" +
            "P13.3 The motor effect\n" +
            "#A Level Chemistry (OCR A)|A level chemistry OCR A\n" +
            "=Chapter 2 Atoms, ions, and compounds\n" +
            "2.1 Atomic structure and isotopes\n" +
            "2.2 Relative mass\n" +
            "2.3 Formulae and equations\n" +
            "=Chapter 3 Amount of substance\n" +
            "3.1 Amount of substance and the mole\n" +
            "3.2 Determination of formulae\n" +
            "3.3 Moles and volumes\n" +
            "3.4 Reacting quantities\n" +
            "=Chapter 4 Acids and redox\n" +
            "4.1 Acids, bases, and neutralisation\n" +
            "4.2 Acid–base titration\n" +
            "4.3 Redox\n" +
            "=Chapter 5 Electrons and bonding\n" +
            "5.1 Electron structure\n" +
            "5.2 Ionic bonding and structure\n" +
            "5.3 Covalent bonding\n" +
            "=Chapter 6 Shapes of molecules and intermolecular forces\n" +
            "6.1 Shapes of molecules and ions\n" +
            "6.2 Electronegativity and polarity\n" +
            "6.3 Intermolecular forces\n" +
            "6.4 Hydrogen bonding\n" +
            "=Chapter 7 Periodicity\n" +
            "7.1 The periodic table\n" +
            "7.2 Ionisation energies\n" +
            "7.3 Periodic trends in bonding and structure\n" +
            "=Chapter 8 Reactivity trends\n" +
            "8.1 Group 2\n" +
            "8.2 The halogens\n" +
            "8.3 Qualitative analysis\n" +
            "=Chapter 9 Enthalpy\n" +
            "9.1 Enthalpy changes\n" +
            "9.2 Measuring enthalpy changes\n" +
            "9.3 Bond enthalpies\n" +
            "9.4 Hess' law and enthalpy cycles\n" +
            "=Chapter 10 Reaction rates and equilibrium\n" +
            "10.1 Reaction rates\n" +
            "10.2 Catalysts\n" +
            "10.3 Boltzmann distribution\n" +
            "10.4 Dynamic equilibrium and le Chatelier's principle\n" +
            "10.5 The equilibrium constant – part 1\n" +
            "=Chapter 11 Basic concepts of organic chemistry\n" +
            "11.1 Organic chemistry\n" +
            "11.2 Nomenclature of organic compounds\n" +
            "11.3 Representing the formulae of organic compounds\n" +
            "11.4 Isomerism\n" +
            "11.5 Introduction to reaction mechanisms\n" +
            "=Chapter 12 Alkanes\n" +
            "12.1 Properties of alkanes\n" +
            "12.2 Chemical reactions of the alkanes\n" +
            "=Chapter 13 Alkenes\n" +
            "13.1 The properties of the alkenes\n" +
            "13.2 Stereoisomerism\n" +
            "13.3 Reactions of alkenes\n" +
            "13.4 Electrophilic addition in alkenes\n" +
            "13.5 Polymerisation in alkenes\n" +
            "=Chapter 14 Alcohols\n" +
            "14.1 Properties of alcohols\n" +
            "14.2 Reactions of alcohols\n" +
            "=Chapter 15 Haloalkanes\n" +
            "15.1 The chemistry of the haloalkanes\n" +
            "15.2 Organohalogen compounds in the environment\n" +
            "=Chapter 16 Organic synthesis\n" +
            "16.1 Practical techniques in organic chemistry\n" +
            "16.2 Synthetic routes\n" +
            "=Chapter 17 Spectroscopy\n" +
            "17.1 Mass spectrometry\n" +
            "17.2 Infrared spectroscopy\n" +
            "=Chapter 18 Rates of reactions\n" +
            "18.1 Orders, rate equations, and rate constants\n" +
            "18.2 Concentration-time graphs\n" +
            "18.3 Rate-concentration graphs and initial rates\n" +
            "18.4 Rate determining step\n" +
            "18.5 Rate constants and temperature\n" +
            "=Chapter 19 Equilibrium\n" +
            "19.1 The equilibrium constant Kc-part 2\n" +
            "19.2 The equilibrium constant Kp\n" +
            "19.3 Controlling the position of equilibrium\n" +
            "=Chapter 20 Acids, bases, and pH\n" +
            "20.1 Bronsted-Lowry acids and bases\n" +
            "20.2 The pH scale and strong acids\n" +
            "20.3 The acid dissociation constant Ka\n" +
            "20.4 The pH of weak acids\n" +
            "20.5 pH and strong bases\n" +
            "=Chapter 21 Buffers and neutralisation\n" +
            "21.1 Buffer solutions\n" +
            "21.2 Buffer solutions in the body\n" +
            "21.3 Neutralisation\n" +
            "=Chapter 22 Enthalpy and entropy\n" +
            "22.1 Lattice enthalpy\n" +
            "22.2 Enthalpy changes in solution\n" +
            "22.3 Factors affecting lattice enthalpy and hydration\n" +
            "22.4 Entropy\n" +
            "22.5 Free energy\n" +
            "=Chapter 23 Redox and electrode potentials\n" +
            "23.1 Redox reactions\n" +
            "23.2 Magnate (VII) redox titrations\n" +
            "23.3 Iodine/thiosulfate redox titrations\n" +
            "23.4 Electrode potentials\n" +
            "23.5 Predictions from electrode potential\n" +
            "23.6 Storage and fuel cells\n" +
            "=Chapter 24 Transition elements\n" +
            "24.1 d-block elements\n" +
            "24.2 The formation and shapes of complex ions\n" +
            "24.3 Stereoisomerism in complex ions\n" +
            "24.4 Ligand substitution and precipitation\n" +
            "24.5 Redox and qualitative analysis\n" +
            "=Chapter 25 Aromatic compounds\n" +
            "25.1 Introducing benzene\n" +
            "25.2 Electrophilic substitution reactions of benzene\n" +
            "25.3 The chemistry of phenol\n" +
            "25.4 Directing groups\n" +
            "=Chapter 26 Carbonyls and carboxylic acids\n" +
            "26.1 Carbonyl compounds\n" +
            "26.2 Identifying aldehydes and ketones\n" +
            "26.3 Carboxylic acids\n" +
            "26.4 Carboxylic acid derivatives\n" +
            "=Chapter 27 Amines, amino acids, and polymers\n" +
            "27.1 Amines\n" +
            "27.2 Amino acids, amides, and chirality\n" +
            "27.3 Condensation polymers\n" +
            "=Chapter 28 Organic synthesis\n" +
            "28.1 Carbon-carbon bond formation\n" +
            "28.2 Further practical techniques\n" +
            "28.3 Further synthetic routes\n" +
            "=Chapter 29 Chromotography and spectroscopy\n" +
            "29.1 Chromotography and functional group analysis\n" +
            "29.2 Nuclear magnetic resonance (NMR) spectroscopy\n" +
            "29.3 Carbon-13 NMR spectroscopy\n" +
            "29.4 Proton NMR spectroscopy\n" +
            "29.5 Interpreting NMR spectra\n" +
            "29.6 Combined techniques\n";
}
