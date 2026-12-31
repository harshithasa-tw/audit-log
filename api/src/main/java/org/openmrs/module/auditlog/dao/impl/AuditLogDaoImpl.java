/*
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at https://www.bahmni.org/license/mplv2hd.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */

package org.openmrs.module.auditlog.dao.impl;


import org.hibernate.Criteria;
import org.hibernate.SessionFactory;
import org.hibernate.criterion.Order;
import org.hibernate.criterion.Restrictions;
import org.hibernate.sql.JoinType;
import org.openmrs.Patient;
import org.openmrs.PatientIdentifier;
import org.openmrs.api.PatientService;
import org.openmrs.api.context.Context;
import org.openmrs.module.auditlog.dao.AuditLogDao;
import org.openmrs.module.auditlog.model.AuditLog;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class AuditLogDaoImpl implements AuditLogDao {
    @Autowired
    private SessionFactory sessionFactory;
    @Autowired
    private PatientService patientService;

    protected static Integer LIMIT = 50;

    @Override
    public List<AuditLog> getLogs(String username, String patientIdentifier, Date startDateTime,
                                  Integer lastAuditLogId, Boolean prev, Boolean defaultView) {
        // prev will be always not null boolean value
        List<AuditLog> logs = new ArrayList<AuditLog>();
        Criteria criteria = sessionFactory.getCurrentSession().createCriteria(AuditLog.class, "auditLog");
        criteria.createAlias("auditLog.user", "user", JoinType.LEFT_OUTER_JOIN);

        criteria.setMaxResults(LIMIT);
        if (prev || defaultView) {
            criteria.addOrder(Order.desc("auditLogId"));
        }
        if (lastAuditLogId != null) {
            criteria.add(prev ? Restrictions.lt("auditLogId", lastAuditLogId)
                    : Restrictions.gt("auditLogId", lastAuditLogId));
        }
        if (startDateTime != null) {
            criteria.add(Restrictions.ge("dateCreated", startDateTime));
        }
        if (username != null) {
            criteria.add(Restrictions.eq("user.username", username));
        }
        if (patientIdentifier != null) {
            String identifier = patientIdentifier.trim();
            List<Patient> patients;
            // The controller already requires app:admin. Bahmni's Admin-App role has "Get Patients" but not
            // "Get Patient Identifiers", which getPatientIdentifiers needs, so allow just this lookup.
            Context.addProxyPrivilege(PrivilegeConstants.GET_PATIENT_IDENTIFIERS);
            try {
                patients = patientService.getPatientIdentifiers(identifier, null, null, null, null)
                        .stream().map(PatientIdentifier::getPatient).distinct().collect(Collectors.toList());
            } finally {
                Context.removeProxyPrivilege(PrivilegeConstants.GET_PATIENT_IDENTIFIERS);
            }
            if (patients.isEmpty()) {
                return logs;
            }
            criteria.add(Restrictions.in("patient", patients));
        }

        logs.addAll(criteria.list());
        if (prev) {
            Collections.reverse(logs);
        }
        return logs;
    }

    @Override
    public void saveAuditLog(AuditLog auditLog) {
        sessionFactory.getCurrentSession().saveOrUpdate(auditLog);
    }


}
