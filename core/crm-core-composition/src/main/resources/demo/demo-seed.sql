-- 可选外贸演示示例数据（仅当 crm.demo.seed.enabled=true 且 crm_customer / crm_product 均为空时执行一次）
-- 占位符 {{DEMO_OWNER_USER_ID}} 与 {{DEMO_DEPT_ID}} 由 DemoDataSeeder 在事务执行前替换为当前管理员 ID（默认 1 / 100）。

UPDATE sys_company_profile
SET company_name = '苏州光储智造科技有限公司',
    company_name_en = 'Suzhou Solar Smart Mfg. Co., Ltd.',
    address = '中国江苏省苏州市工业园区星湖街 88 号',
    address_en = 'No. 88 Xinghu Street, Suzhou Industrial Park, Jiangsu, China',
    phone = '+86-512-6666-8800',
    email = 'sales@solarsmart.example',
    website = 'https://www.solarsmart.example',
    tax_no = '91320594MA2DEMO001',
    default_pi_terms = '1. Payment Term: 30% T/T deposit in advance, 70% balance before shipment against B/L copy.\n2. Production Lead Time: 15-20 working days upon receipt of deposit.\n3. Warranty: 12-year product warranty & 25-year linear power output guarantee.',
    updater = {{DEMO_OWNER_USER_ID}}
WHERE id = 1
  AND deleted_millis = 0
  AND (company_name IS NULL OR company_name = '');

INSERT INTO sys_company_bank_account
(id, currency, account_label, beneficiary_name, bank_name, bank_address, account_no, swift_code, iban, is_default, sort, remark, creator, updater)
VALUES
(900001, 'USD', '香港汇丰美元主账户', 'SUZHOU SOLAR SMART MFG. CO., LIMITED', 'THE HONGKONG AND SHANGHAI BANKING CORPORATION LIMITED', '1 Queens Road Central, Hong Kong', '808-123456-838', 'HSBCHKHHHKH', NULL, 1, 1, '默认美元 T/T 收款户', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900002, 'EUR', '法兰克福欧元收款账户', 'SUZHOU SOLAR SMART MFG. CO., LIMITED', 'DEUTSCHE BANK AG FRANKFURT', 'Taunusanlage 12, 60325 Frankfurt am Main, Germany', '400-987654-01', 'DEUTDEFFXXX', 'DE89370400440532013000', 1, 2, '欧洲买家 SEPA 欧元收款户', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO sys_dept (id, parent_id, ancestors, name, sort, status, creator, updater)
VALUES
(900011, 100, '0,100', '欧美大客户部', 1, 0, {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900012, 100, '0,100', '亚太新兴市场部', 2, 0, {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO crm_product_category (id, parent_id, ancestors, name, code, owner_user_id, sort, status, creator, updater)
VALUES
(900021, 0, '0', '光伏组件', 'PV_MODULE', {{DEMO_OWNER_USER_ID}}, 1, 0, {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900022, 0, '0', '储能设备', 'ESS_SYSTEM', {{DEMO_OWNER_USER_ID}}, 2, 0, {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO crm_product
(id, sku, name, name_en, category_id, unit, moq, spec, hs_code, currency, base_price, floor_price, cost_price, status, remark, creator, updater)
VALUES
(900031, 'SOLAR-550W', '550W 单晶双玻光伏组件', '550W Mono Bifacial Solar Panel', 900021, 'PCS', 31, '2278x1134x30mm / IP68 / TUV & CE', '85414300', 'USD', 92.5000, 84.0000, 69.0000, 0, '主力出口高柜整托型号（每托 31 片）', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900032, 'BESS-100KWH', '100kWh 工商业液冷储能一体柜', '100kWh C&I Liquid-Cooled BESS Cabinet', 900022, 'SET', 1, '100kWh / 50kW PCS / LiFePO4 / UL9540', '85076000', 'USD', 18500.0000, 17200.0000, 14600.0000, 0, '支持并离网切换与 EMS 远程监控', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900033, 'INV-50KW', '50kW 三相储能逆变器', '50kW Hybrid Solar Inverter', 900022, 'SET', 2, 'Three-Phase 400V / MPPT x4 / IP65', '85044099', 'EUR', 3850.0000, 3500.0000, 2950.0000, 0, '欧洲 VDE-AR-N 4105 认证', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO crm_customer
(id, name, normalized_name, website, domain, country_code, level, stage, source, tags, owner_user_id, dept_id, owner_time, contact_next_time, remark, creator, updater)
VALUES
(900041, 'Acme Solar GmbH', 'acme solar', 'https://www.acmesolar.example', 'acmesolar.example', 'DE', 'A', 'DEAL', 'EXHIBITION', '德国EPC,季度返单,光伏储能', {{DEMO_OWNER_USER_ID}}, {{DEMO_DEPT_ID}}, DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 20 DAY), DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 2 DAY), 'Intersolar Munich 拜访老客户，季度采购 550W 组件', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900042, 'Nordic Grid AB', 'nordic grid', 'https://www.nordicgrid.example', 'nordicgrid.example', 'SE', 'B', 'SAMPLE', 'WEBSITE', '北欧储能,高潜客户', {{DEMO_OWNER_USER_ID}}, {{DEMO_DEPT_ID}}, DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 5 DAY), DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 1 DAY), '正在推进 100kWh 液冷储能样机测试', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900043, 'Pacific Energy Pty Ltd', 'pacific energy', 'https://www.pacificenergy.example', 'pacificenergy.example', 'AU', 'C', 'INQUIRY', 'EMAIL', '澳洲分销商', NULL, NULL, NULL, NULL, '公海待领示例客户（来自官网留资）', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO crm_contact
(id, customer_id, name, title, email, normalized_email, email_domain, mobile, normalized_mobile, whatsapp, normalized_whatsapp, primary_contact, remark, creator, updater)
VALUES
(900051, 900041, 'Hans Weber', 'Purchasing Director', 'hans@acmesolar.example', 'hans@acmesolar.example', 'acmesolar.example', '+49-89-5550192', '+49895550192', '+49-170-5550192', '+491705550192', 1, '德语/英语对接顺畅，关注交期与 TUV 报告', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900052, 900042, 'Erik Lindqvist', 'Head of Supply Chain', 'erik@nordicgrid.example', 'erik@nordicgrid.example', 'nordicgrid.example', '+46-8-5550148', '+4685550148', '+46-70-5550148', '+46705550148', 1, '已索要 EMS 通讯协议白皮书', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900053, 900043, 'Olivia Taylor', 'Procurement Lead', 'olivia@pacificenergy.example', 'olivia@pacificenergy.example', 'pacificenergy.example', '+61-2-5550188', '+6125550188', NULL, NULL, 1, 'CEC 认证核对中', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO crm_lead
(id, name, contact_name, contact_title, email, mobile, whatsapp, website, country_code, source, product_intent, status, owner_user_id, dept_id, contact_next_time, remark, creator, updater)
VALUES
(900061, 'Iberia Clean Power S.L.', 'Carlos Mendoza', 'Operations Manager', 'carlos@iberiaclean.example', '+34-91-5550132', '+34-600-5550132', 'https://www.iberiaclean.example', 'ES', 'ALIBABA', '询价 2 个 40HQ 550W 组件，要求 CIF Valencia 报价', 1, {{DEMO_OWNER_USER_ID}}, {{DEMO_DEPT_ID}}, DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 1 DAY), '已发目录册，约明晚 WhatsApp 确认装箱数量', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900062, 'Rheinwerk Industrie AG', 'Lukas Becker', 'Project Engineer', 'lukas@rheinwerk.example', '+41-44-5550164', NULL, 'https://www.rheinwerk.example', 'CH', 'LINKEDIN', '工商业屋顶配储方案 200kWh + 50kW 逆变器', 0, {{DEMO_OWNER_USER_ID}}, {{DEMO_DEPT_ID}}, DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 2 DAY), '领英开发线索，待首次邮件跟进', {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO crm_inquiry
(id, source, subject, content, company_name, contact_name, email, mobile, country_code, product_id, product_category_id, expected_quantity, grade, grade_reason, status, owner_user_id, dept_id, assign_rule, assign_time, sla_deadline_time, creator, updater)
VALUES
(900071, 'WEBSITE_FORM', 'RFQ: 1x 40HQ 550W Solar Panels CIF Hamburg', 'Hi team, please share your best CIF Hamburg price and TUV certificate for 1x 40HQ container of 550W bifacial panels.', 'Elbe Renewables GmbH', 'Stefan Klein', 'stefan@elberenewables.example', '+49-40-5550170', 'DE', 900031, 900021, 620, 'A', '明确采购型号与整柜数量，目标港口清晰', 3, {{DEMO_OWNER_USER_ID}}, {{DEMO_DEPT_ID}}, 'PRODUCT_LINE', UTC_TIMESTAMP(3), DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 24 HOUR), {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900072, 'EMAIL', 'Inquiry for 100kWh BESS & 50kW Inverter specs', 'We are planning a commercial microgrid pilot in Warsaw and need datasheet + lead time for 100kWh cabinet.', 'Vistula Energy Sp. z o.o.', 'Piotr Nowak', 'piotr@vistulaenergy.example', '+48-22-5550119', 'PL', 900032, 900022, 4, 'B', '东欧微电网项目明确采购意向，待核实并网标准', 2, NULL, NULL, NULL, NULL, NULL, {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});

INSERT INTO crm_activity_task
(id, title, content, task_type, priority, status, due_time, biz_type, biz_id, customer_id, contact_id, assignee_user_id, dept_id, creator, updater)
VALUES
(900081, '发送 Nordic Grid 100kWh 储能柜 PI 及英文装箱单', '按 EUR / USD 两种口径核对运费与交期后发出形式发票', 'QUOTE', 3, 0, DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 6 HOUR), 'customer', 900042, 900042, 900052, {{DEMO_OWNER_USER_ID}}, {{DEMO_DEPT_ID}}, {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}}),
(900082, '跟进 Iberia Clean Power 西班牙 CIF Valencia 整柜报价', '确认 620 片（1x 40HQ）550W 组件到港船期', 'FOLLOW_UP', 2, 0, DATE_ADD(UTC_TIMESTAMP(3), INTERVAL 24 HOUR), 'lead', 900061, NULL, NULL, {{DEMO_OWNER_USER_ID}}, {{DEMO_DEPT_ID}}, {{DEMO_OWNER_USER_ID}}, {{DEMO_OWNER_USER_ID}});
